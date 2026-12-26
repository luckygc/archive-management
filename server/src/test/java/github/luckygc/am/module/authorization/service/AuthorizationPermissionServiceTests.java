package github.luckygc.am.module.authorization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.common.security.AccessTokenGrant;
import github.luckygc.am.common.security.AccessTokenGrantHolder;
import github.luckygc.am.common.security.AccessTokenSubjectType;
import github.luckygc.am.module.authorization.AuthorizationPermission;
import github.luckygc.am.module.authorization.AuthorizationRole;
import github.luckygc.am.module.authorization.AuthorizationRolePermissionRelation;
import github.luckygc.am.module.authorization.AuthorizationUserRoleRelation;
import github.luckygc.am.module.authorization.repository.AuthorizationPermissionDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationRoleDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationRolePermissionRelationDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationUserRoleRelationDataRepository;

@DisplayName("功能权限服务")
class AuthorizationPermissionServiceTests {

    private AuthorizationPermissionDataRepository permissionRepository;
    private AuthorizationRoleDataRepository roleRepository;
    private AuthorizationRolePermissionRelationDataRepository rolePermissionRepository;
    private AuthorizationUserRoleRelationDataRepository userRoleRelationRepository;
    private AuthorizationServiceAccountRoleService serviceAccountRoleService;
    private AuthorizationPermissionService permissionService;

    @BeforeEach
    void setUp() {
        permissionRepository = mock(AuthorizationPermissionDataRepository.class);
        roleRepository = mock(AuthorizationRoleDataRepository.class);
        rolePermissionRepository = mock(AuthorizationRolePermissionRelationDataRepository.class);
        userRoleRelationRepository = mock(AuthorizationUserRoleRelationDataRepository.class);
        serviceAccountRoleService = mock(AuthorizationServiceAccountRoleService.class);
        permissionService =
                new AuthorizationPermissionService(
                        permissionRepository,
                        roleRepository,
                        rolePermissionRepository,
                        userRoleRelationRepository,
                        serviceAccountRoleService);
    }

    @AfterEach
    void tearDown() {
        AccessTokenGrantHolder.clear();
    }

    @Test
    @DisplayName("枚举权限点时返回稳定目录")
    void listPermissionCatalogShouldExposeStableCodes() {
        List<AuthorizationPermissionService.PermissionDefinition> permissions =
                permissionService.listPermissionCatalog();

        assertThat(permissions)
                .extracting(AuthorizationPermissionService.PermissionDefinition::permissionCode)
                .contains(
                        "archive:item:read",
                        "archive:item:create",
                        "archive:item:update",
                        "archive:item:download-electronic-file",
                        "archive:export",
                        "archive:metadata:manage",
                        "authentication:service-account:manage",
                        "authentication:access-token:manage",
                        "authentication:api-call:read");
    }

    @Test
    @DisplayName("保存角色权限时拒绝未知权限编码")
    void saveRolePermissionsShouldRejectUnknownCode() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));

        assertThatThrownBy(
                        () ->
                                permissionService.saveRolePermissions(
                                        1L, List.of("archive:item:read", "unknown:permission")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("未知功能权限");
    }

    @Test
    @DisplayName("保存角色权限时覆盖已有绑定")
    void saveRolePermissionsShouldReplaceRelations() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));
        when(permissionRepository.findByPermissionCode("archive:item:read"))
                .thenReturn(permission(10L, "archive:item:read"));
        when(permissionRepository.findByPermissionCode("archive:item:update"))
                .thenReturn(permission(11L, "archive:item:update"));

        permissionService.saveRolePermissions(
                1L, List.of("archive:item:read", "archive:item:update"));

        verify(rolePermissionRepository).deleteByRoleId(1L);
        verify(rolePermissionRepository).insert(relation(1L, 10L));
        verify(rolePermissionRepository).insert(relation(1L, 11L));
    }

    @Test
    @DisplayName("计算用户权限时忽略禁用角色")
    void listUserPermissionCodesShouldIgnoreDisabledRoles() {
        when(userRoleRelationRepository.findByUserId(7L))
                .thenReturn(List.of(userRole(7L, 1L), userRole(7L, 2L)));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));
        when(roleRepository.findById(2L)).thenReturn(Optional.of(disabledRole(2L)));
        when(rolePermissionRepository.findByRoleId(1L)).thenReturn(List.of(relation(1L, 10L)));
        when(permissionRepository.findById(10L))
                .thenReturn(Optional.of(permissionEntity(10L, "archive:item:read")));

        List<String> permissionCodes = permissionService.listUserPermissionCodes(7L);

        assertThat(permissionCodes).containsExactly("archive:item:read");
    }

    @Test
    @DisplayName("超级管理员拥有任意功能权限")
    void superAdminShouldHaveAnyPermission() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        AuthorizationRole role = enabledRole(1L);
        role.setRoleName(AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));

        assertThat(permissionService.isSuperAdmin(7L)).isTrue();
        assertThat(permissionService.hasPermission(7L, "custom:any-permission")).isTrue();
        assertThat(permissionService.listUserPermissionCodes(7L))
                .contains(
                        "archive:item:read",
                        "archive:item:create",
                        "archive:metadata:manage",
                        "archive:data-scope:manage");
    }

    @Test
    @DisplayName("服务账号令牌 scope 只保留角色权限的子集")
    void serviceAccountTokenScopeIntersectsRolePermissions() {
        when(serviceAccountRoleService.listAssignedRoles(9L)).thenReturn(List.of(enabledRole(2L)));
        when(rolePermissionRepository.findByRoleId(2L))
                .thenReturn(List.of(relation(2L, 3L), relation(2L, 4L)));
        when(permissionRepository.findById(3L))
                .thenReturn(Optional.of(permission(3L, "archive:item:read")));
        when(permissionRepository.findById(4L))
                .thenReturn(Optional.of(permission(4L, "archive:item:create")));
        AccessTokenGrantHolder.set(
                new AccessTokenGrant(
                        1L,
                        AccessTokenSubjectType.SERVICE_ACCOUNT,
                        9L,
                        null,
                        Set.of("archive:item:read")));
        try {
            assertThat(permissionService.hasPermission(-1L, "archive:item:read")).isTrue();
            assertThat(permissionService.hasPermission(-1L, "archive:item:create")).isFalse();
            assertThat(permissionService.listUserPermissionCodes(-1L))
                    .containsExactly("archive:item:read");
            assertThat(permissionService.isSuperAdmin(-1L)).isFalse();
        } finally {
            AccessTokenGrantHolder.clear();
        }
    }

    @Test
    @DisplayName("会话用户未分配角色时拒绝权限检查")
    void sessionUserWithoutRolesShouldBeDenied() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of());

        assertThat(permissionService.hasPermission(7L, "archive:item:read")).isFalse();
        assertThatThrownBy(
                        () ->
                                permissionService.requirePermission(
                                        7L, AuthorizationPermissionCode.ARCHIVE_ITEM_READ))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("会话用户角色缺少目标权限时拒绝权限检查")
    void sessionUserWithRoleLackingPermissionShouldBeDenied() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));
        when(rolePermissionRepository.findByRoleId(1L)).thenReturn(List.of(relation(1L, 10L)));
        when(permissionRepository.findById(10L))
                .thenReturn(Optional.of(permission(10L, "archive:item:read")));

        assertThat(permissionService.hasPermission(7L, "archive:item:create")).isFalse();
        assertThatThrownBy(
                        () ->
                                permissionService.requirePermission(
                                        7L, AuthorizationPermissionCode.ARCHIVE_ITEM_CREATE))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("会话用户仅持有停用角色时拒绝权限检查")
    void sessionUserWithDisabledRoleShouldBeDenied() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(disabledRole(1L)));
        when(rolePermissionRepository.findByRoleId(1L)).thenReturn(List.of(relation(1L, 10L)));
        when(permissionRepository.findById(10L))
                .thenReturn(Optional.of(permission(10L, "archive:item:read")));

        assertThat(permissionService.hasPermission(7L, "archive:item:read")).isFalse();
        assertThatThrownBy(
                        () ->
                                permissionService.requirePermission(
                                        7L, AuthorizationPermissionCode.ARCHIVE_ITEM_READ))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("会话用户持有启用角色且包含目标权限时放行")
    void sessionUserWithEnabledRoleHoldingPermissionShouldBeAllowed() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));
        when(rolePermissionRepository.findByRoleId(1L)).thenReturn(List.of(relation(1L, 10L)));
        when(permissionRepository.findById(10L))
                .thenReturn(Optional.of(permission(10L, "archive:item:read")));

        assertThat(permissionService.hasPermission(7L, "archive:item:read")).isTrue();
        assertThatCode(
                        () ->
                                permissionService.requirePermission(
                                        7L, AuthorizationPermissionCode.ARCHIVE_ITEM_READ))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("用户令牌 scope 只允许用户角色权限与令牌范围的交集")
    void userTokenScopeShouldRestrictPermissionsToIntersection() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(enabledRole(1L)));
        when(rolePermissionRepository.findByRoleId(1L))
                .thenReturn(List.of(relation(1L, 10L), relation(1L, 11L)));
        when(permissionRepository.findById(10L))
                .thenReturn(Optional.of(permission(10L, "archive:item:read")));
        when(permissionRepository.findById(11L))
                .thenReturn(Optional.of(permission(11L, "archive:item:create")));
        AccessTokenGrantHolder.set(
                new AccessTokenGrant(
                        2L,
                        AccessTokenSubjectType.USER,
                        7L,
                        7L,
                        Set.of("archive:item:read", "archive:item:delete")));
        try {
            assertThat(permissionService.hasPermission(7L, "archive:item:read")).isTrue();
            assertThatCode(
                            () ->
                                    permissionService.requirePermission(
                                            7L, AuthorizationPermissionCode.ARCHIVE_ITEM_READ))
                    .doesNotThrowAnyException();

            assertThat(permissionService.hasPermission(7L, "archive:item:create")).isFalse();
            assertThatThrownBy(
                            () ->
                                    permissionService.requirePermission(
                                            7L, AuthorizationPermissionCode.ARCHIVE_ITEM_CREATE))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);

            assertThat(permissionService.hasPermission(7L, "archive:item:delete")).isFalse();
            assertThatThrownBy(
                            () ->
                                    permissionService.requirePermission(
                                            7L, AuthorizationPermissionCode.ARCHIVE_ITEM_DELETE))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        } finally {
            AccessTokenGrantHolder.clear();
        }
    }

    @Test
    @DisplayName("hasSuperAdminRole 按目标用户持久化角色判断，不受当前访问令牌 scope 影响")
    void hasSuperAdminRoleShouldIgnoreActiveAccessTokenGrant() {
        when(userRoleRelationRepository.findByUserId(7L)).thenReturn(List.of(userRole(7L, 1L)));
        AuthorizationRole role = enabledRole(1L);
        role.setRoleName(AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        AccessTokenGrantHolder.set(
                new AccessTokenGrant(
                        1L,
                        AccessTokenSubjectType.USER,
                        7L,
                        7L,
                        Set.of("authentication:user:manage")));
        try {
            assertThat(permissionService.isSuperAdmin(7L)).isFalse();
            assertThat(permissionService.hasSuperAdminRole(7L)).isTrue();
        } finally {
            AccessTokenGrantHolder.clear();
        }
    }

    private static AuthorizationPermission permissionEntity(Long id, String permissionCode) {
        AuthorizationPermission permission = new AuthorizationPermission();
        permission.setId(id);
        permission.setPermissionCode(permissionCode);
        permission.setPermissionName(permissionCode);
        permission.setModuleCode("archive");
        permission.setEnabled(true);
        return permission;
    }

    private static AuthorizationPermission permission(Long id, String permissionCode) {
        return permissionEntity(id, permissionCode);
    }

    private static AuthorizationRole enabledRole(Long id) {
        AuthorizationRole role = new AuthorizationRole();
        role.setId(id);
        role.setRoleName("角色" + id);
        role.setEnabled(true);
        return role;
    }

    private static AuthorizationRole disabledRole(Long id) {
        AuthorizationRole role = enabledRole(id);
        role.setEnabled(false);
        return role;
    }

    private static AuthorizationUserRoleRelation userRole(Long userId, Long roleId) {
        AuthorizationUserRoleRelation relation = new AuthorizationUserRoleRelation();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }

    private static AuthorizationRolePermissionRelation relation(Long roleId, Long permissionId) {
        AuthorizationRolePermissionRelation relation = new AuthorizationRolePermissionRelation();
        relation.setRoleId(roleId);
        relation.setPermissionId(permissionId);
        return relation;
    }
}
