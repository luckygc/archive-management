package github.luckygc.am.module.authentication.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import github.luckygc.am.module.authentication.AuthenticationUser;
import github.luckygc.am.module.authentication.ServiceAccount;
import github.luckygc.am.module.authentication.ServiceAccountStatus;
import github.luckygc.am.module.authentication.repository.AuthenticationUserDataRepository;
import github.luckygc.am.module.authentication.repository.ServiceAccountDataRepository;
import github.luckygc.am.module.authentication.service.ServiceAccountManagementService.CreateServiceAccountRequest;
import github.luckygc.am.module.authentication.service.ServiceAccountManagementService.ServiceAccountResponse;
import github.luckygc.am.module.authentication.service.ServiceAccountManagementService.UpdateServiceAccountRequest;
import github.luckygc.am.module.authorization.AuthorizationRole;
import github.luckygc.am.module.authorization.AuthorizationServiceAccountRoleRelation;
import github.luckygc.am.module.authorization.repository.AuthorizationRoleDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationServiceAccountRoleRelationDataRepository;
import github.luckygc.am.module.authorization.service.AuthorizationPermissionService;
import github.luckygc.am.module.authorization.service.AuthorizationServiceAccountRoleService;

@DisplayName("服务账号管理服务")
class ServiceAccountManagementServiceTests {

    private static final Long OPERATOR_ID = 1L;
    private static final Long OWNER_ID = 2L;
    private static final Instant NOW = Instant.parse("2026-08-09T00:00:00Z");

    private ServiceAccountDataRepository serviceAccountRepository;
    private AuthenticationUserDataRepository userRepository;
    private AuthorizationPermissionService permissionService;
    private AuthorizationRoleDataRepository roleRepository;
    private AuthorizationServiceAccountRoleRelationDataRepository roleRelationRepository;
    private AccessTokenUsageService tokenUsageService;
    private ServiceAccountManagementService service;

    @BeforeEach
    void setUp() {
        serviceAccountRepository = mock(ServiceAccountDataRepository.class);
        userRepository = mock(AuthenticationUserDataRepository.class);
        permissionService = mock(AuthorizationPermissionService.class);
        roleRepository = mock(AuthorizationRoleDataRepository.class);
        roleRelationRepository = mock(AuthorizationServiceAccountRoleRelationDataRepository.class);
        tokenUsageService = mock(AccessTokenUsageService.class);
        service =
                new ServiceAccountManagementService(
                        serviceAccountRepository,
                        userRepository,
                        permissionService,
                        new AuthorizationServiceAccountRoleService(
                                roleRepository, roleRelationRepository),
                        tokenUsageService,
                        Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("非超级管理员创建服务账号时不能分配超级管理员角色")
    void createShouldRejectSuperAdminRoleForNonSuperAdmin() {
        AuthenticationUser owner = user(OWNER_ID, "owner");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(serviceAccountRepository.findByName("bot")).thenReturn(null);
        when(serviceAccountRepository.insert(any()))
                .thenAnswer(
                        inv -> {
                            ServiceAccount account = inv.getArgument(0);
                            account.setId(10L);
                            return account;
                        });
        when(roleRelationRepository.findByServiceAccountId(10L)).thenReturn(List.of());
        when(roleRepository.findById(99L)).thenReturn(Optional.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:service-account:manage"));

        assertThatThrownBy(
                        () ->
                                service.create(
                                        new CreateServiceAccountRequest(
                                                "bot", "desc", OWNER_ID, List.of(99L)),
                                        OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(roleRelationRepository, never()).insert(any());
    }

    @Test
    @DisplayName("非超级管理员创建服务账号时不能委派未持有权限的角色")
    void createShouldRejectUnheldPermissionRoleForNonSuperAdmin() {
        AuthenticationUser owner = user(OWNER_ID, "owner");
        AuthorizationRole archiveAdminRole = enabledRole(20L, "档案管理员");
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(serviceAccountRepository.findByName("bot")).thenReturn(null);
        when(serviceAccountRepository.insert(any()))
                .thenAnswer(
                        inv -> {
                            ServiceAccount account = inv.getArgument(0);
                            account.setId(10L);
                            return account;
                        });
        when(roleRelationRepository.findByServiceAccountId(10L)).thenReturn(List.of());
        when(roleRepository.findById(20L)).thenReturn(Optional.of(archiveAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:service-account:manage"));
        when(permissionService.listRolePermissionCodes(20L))
                .thenReturn(List.of("archive:item:delete"));

        assertThatThrownBy(
                        () ->
                                service.create(
                                        new CreateServiceAccountRequest(
                                                "bot", "desc", OWNER_ID, List.of(20L)),
                                        OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(roleRelationRepository, never()).insert(any());
    }

    @Test
    @DisplayName("超级管理员创建服务账号时可以分配超级管理员角色")
    void createShouldAllowSuperAdminRoleForSuperAdminOperator() {
        AuthenticationUser owner = user(OWNER_ID, "owner");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        ServiceAccount saved = account(10L, "bot");
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(userRepository.findByIdIn(List.of(OWNER_ID))).thenReturn(List.of(owner));
        when(serviceAccountRepository.findByName("bot")).thenReturn(null);
        when(serviceAccountRepository.insert(any())).thenReturn(saved);
        when(serviceAccountRepository.findById(10L)).thenReturn(Optional.of(saved));
        when(roleRelationRepository.findByServiceAccountId(10L))
                .thenReturn(List.of(), List.of(relation(10L, 99L)));
        when(roleRepository.findById(99L)).thenReturn(Optional.of(superAdminRole));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(true);

        ServiceAccountResponse response =
                service.create(
                        new CreateServiceAccountRequest("bot", "desc", OWNER_ID, List.of(99L)),
                        OPERATOR_ID);

        assertThat(response.roleIds()).containsExactly(99L);
        verify(roleRelationRepository).insert(any());
    }

    @Test
    @DisplayName("非超级管理员不能修改超级管理员服务账号")
    void updateShouldRejectSuperAdminServiceAccountForNonSuperAdmin() {
        ServiceAccount target = account(10L, "super-bot");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(serviceAccountRepository.findById(10L)).thenReturn(Optional.of(target));
        when(roleRelationRepository.findByServiceAccountId(10L))
                .thenReturn(List.of(relation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);

        assertThatThrownBy(
                        () ->
                                service.update(
                                        10L,
                                        new UpdateServiceAccountRequest(
                                                null,
                                                false,
                                                null,
                                                null,
                                                ServiceAccountStatus.DISABLED),
                                        OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(serviceAccountRepository, never()).update(any());
    }

    @Test
    @DisplayName("非超级管理员不能替换或移除超级管理员服务账号的角色")
    void replaceRolesShouldRejectSuperAdminServiceAccountForNonSuperAdmin() {
        ServiceAccount target = account(10L, "super-bot");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(serviceAccountRepository.findById(10L)).thenReturn(Optional.of(target));
        when(roleRelationRepository.findByServiceAccountId(10L))
                .thenReturn(List.of(relation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:service-account:manage"));

        assertThatThrownBy(() -> service.replaceRoles(10L, List.of(), OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(roleRelationRepository, never()).deleteByServiceAccountId(any());
    }

    @Test
    @DisplayName("非超级管理员不能删除超级管理员服务账号")
    void deleteShouldRejectSuperAdminServiceAccountForNonSuperAdmin() {
        ServiceAccount target = account(10L, "super-bot");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(serviceAccountRepository.findById(10L)).thenReturn(Optional.of(target));
        when(roleRelationRepository.findByServiceAccountId(10L))
                .thenReturn(List.of(relation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(10L, OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(serviceAccountRepository, never()).delete(any());
        verify(roleRelationRepository, never()).deleteByServiceAccountId(any());
        verify(tokenUsageService, never()).revokeActiveForServiceAccount(any());
    }

    @Test
    @DisplayName("超级管理员可以更新和删除超级管理员服务账号")
    void superAdminShouldUpdateAndDeleteSuperAdminServiceAccount() {
        ServiceAccount target = account(10L, "super-bot");
        AuthenticationUser owner = user(OWNER_ID, "owner");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(serviceAccountRepository.findById(10L)).thenReturn(Optional.of(target));
        when(userRepository.findByIdIn(List.of(OWNER_ID))).thenReturn(List.of(owner));
        when(roleRelationRepository.findByServiceAccountId(10L))
                .thenReturn(List.of(relation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(true);

        ServiceAccountResponse updated =
                service.update(
                        10L,
                        new UpdateServiceAccountRequest(
                                null, false, null, null, ServiceAccountStatus.DISABLED),
                        OPERATOR_ID);
        assertThat(updated.status()).isEqualTo(ServiceAccountStatus.DISABLED.name());

        service.delete(10L, OPERATOR_ID);
        verify(serviceAccountRepository).delete(target);
        verify(roleRelationRepository).deleteByServiceAccountId(10L);
        verify(tokenUsageService).revokeActiveForServiceAccount(10L);
    }

    private static AuthenticationUser user(Long id, String username) {
        AuthenticationUser user = new AuthenticationUser();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username);
        user.setEnabled(true);
        return user;
    }

    private static ServiceAccount account(Long id, String name) {
        ServiceAccount account = new ServiceAccount();
        account.setId(id);
        account.setName(name);
        account.setOwnerUserId(OWNER_ID);
        account.setStatus(ServiceAccountStatus.ACTIVE);
        account.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return account;
    }

    private static AuthorizationRole enabledRole(Long id, String roleName) {
        AuthorizationRole role = new AuthorizationRole();
        role.setId(id);
        role.setRoleName(roleName);
        role.setEnabled(true);
        return role;
    }

    private static AuthorizationServiceAccountRoleRelation relation(
            Long serviceAccountId, Long roleId) {
        AuthorizationServiceAccountRoleRelation relation =
                new AuthorizationServiceAccountRoleRelation();
        relation.setServiceAccountId(serviceAccountId);
        relation.setRoleId(roleId);
        return relation;
    }
}
