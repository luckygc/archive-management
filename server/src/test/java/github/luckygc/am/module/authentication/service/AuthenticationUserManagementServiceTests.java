package github.luckygc.am.module.authentication.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.data.page.CursoredPage;
import jakarta.data.page.PageRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.module.authentication.AuthenticationUser;
import github.luckygc.am.module.authentication.repository.AuthenticationUserDataRepository;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.AuthenticationUserDto;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.CreateAuthenticationUserRequest;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.ResetPasswordRequest;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.RoleSummary;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.SaveUserRolesRequest;
import github.luckygc.am.module.authentication.service.AuthenticationUserManagementService.UpdateAuthenticationUserRequest;
import github.luckygc.am.module.authorization.AuthorizationRole;
import github.luckygc.am.module.authorization.AuthorizationUserRoleRelation;
import github.luckygc.am.module.authorization.repository.AuthorizationRoleDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationUserRoleRelationDataRepository;
import github.luckygc.am.module.authorization.service.AuthorizationPermissionCode;
import github.luckygc.am.module.authorization.service.AuthorizationPermissionService;
import github.luckygc.am.module.authorization.service.AuthorizationUserRoleService;
import github.luckygc.am.module.organization.service.OrganizationDepartmentService;
import github.luckygc.am.module.organization.service.OrganizationDepartmentService.OrganizationDepartmentResponse;

@DisplayName("用户管理服务")
class AuthenticationUserManagementServiceTests {

    private AuthenticationUserDataRepository userRepository;
    private AuthorizationRoleDataRepository roleRepository;
    private AuthorizationUserRoleRelationDataRepository userRoleRelationRepository;
    private AuthorizationPermissionService permissionService;
    private OrganizationDepartmentService departmentService;
    private PasswordEncoder passwordEncoder;
    private TotpCredentialService totpCredentialService;
    private AuthenticationUserManagementService userService;

    private static final Long OPERATOR_ID = 1L;

    @BeforeEach
    void setUp() {
        userRepository = mock(AuthenticationUserDataRepository.class);
        roleRepository = mock(AuthorizationRoleDataRepository.class);
        userRoleRelationRepository = mock(AuthorizationUserRoleRelationDataRepository.class);
        permissionService = mock(AuthorizationPermissionService.class);
        departmentService = mock(OrganizationDepartmentService.class);
        passwordEncoder = mock(PasswordEncoder.class);
        totpCredentialService = mock(TotpCredentialService.class);
        userService =
                new AuthenticationUserManagementService(
                        userRepository,
                        new AuthorizationUserRoleService(
                                roleRepository, userRoleRelationRepository),
                        permissionService,
                        departmentService,
                        passwordEncoder,
                        totpCredentialService);
    }

    // ── createUser ──

    @Test
    @DisplayName("创建用户成功并返回用户信息")
    void createUserShouldSucceed() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest(
                        "zhangsan", "secret123", "张三", "zhangsan@example.com", "13800138000");
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(userRepository.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result = userService.createUser(request, OPERATOR_ID);

        assertThat(result.id()).isNull(); // ID is assigned by DB, not set in the mock
        assertThat(result.username()).isEqualTo("zhangsan");
        assertThat(result.displayName()).isEqualTo("张三");
        assertThat(result.email()).isEqualTo("zhangsan@example.com");
        verify(userRepository).insert(any());
    }

    @Test
    @DisplayName("创建用户时用户名为空则拒绝")
    void createUserShouldRejectBlankUsername() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("  ", "secret123", null, null, null);

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户名不能为空");

        verify(userRepository, never()).insert(any());
    }

    @Test
    @DisplayName("创建用户时密码为空则拒绝")
    void createUserShouldRejectBlankPassword() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "", null, null, null);

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("密码不能为空");

        verify(userRepository, never()).insert(any());
    }

    @Test
    @DisplayName("创建用户时用户名已存在则拒绝")
    void createUserShouldRejectDuplicateUsername() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "secret123", "张三", null, null);
        when(userRepository.findOptionalByUsername("zhangsan"))
                .thenReturn(userEntity(10L, "zhangsan"));

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户名已存在");

        verify(userRepository, never()).insert(any());
    }

    @Test
    @DisplayName("创建用户时 displayName 为空则拒绝")
    void createUserShouldRejectBlankDisplayName() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "secret123", null, null, null);
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(userRepository.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("显示名称不能为空");

        verify(userRepository, never()).insert(any());
    }

    @Test
    @DisplayName("创建用户时文本字段裁剪首尾空白")
    void createUserShouldTrimTextFields() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest(
                        " zhangsan ",
                        "secret123",
                        " 张三 ",
                        " zhangsan@example.com ",
                        " 13800138000 ");
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(userRepository.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result = userService.createUser(request, OPERATOR_ID);

        assertThat(result.username()).isEqualTo("zhangsan");
        assertThat(result.displayName()).isEqualTo("张三");
        assertThat(result.email()).isEqualTo("zhangsan@example.com");
        assertThat(result.mobilePhone()).isEqualTo("13800138000");
    }

    @Test
    @DisplayName("创建用户时密码已加密存储")
    void createUserShouldEncodePassword() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "secret123", "张三", null, null);
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(userRepository.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        userService.createUser(request, OPERATOR_ID);

        verify(passwordEncoder).encode("secret123");
    }

    @Test
    @DisplayName("创建用户保存所属部门并返回部门展示字段")
    void createUserShouldSaveDepartment() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "secret123", "张三", null, null, 3L);
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(departmentService.requireEnabledDepartment(3L)).thenReturn(department(3L, true));
        when(departmentService.getDepartment(3L)).thenReturn(department(3L, true));
        when(userRepository.insert(any()))
                .thenAnswer(
                        inv -> {
                            AuthenticationUser u = inv.getArgument(0);
                            u.setId(10L);
                            return u;
                        });

        AuthenticationUserDto result = userService.createUser(request, OPERATOR_ID);

        assertThat(result.departmentId()).isEqualTo(3L);
        assertThat(result.departmentCode()).isEqualTo("D003");
        assertThat(result.departmentName()).isEqualTo("档案部");
        verify(departmentService).requireEnabledDepartment(3L);
    }

    @Test
    @DisplayName("创建用户拒绝停用部门")
    void createUserShouldRejectDisabledDepartment() {
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("zhangsan", "secret123", "张三", null, null, 3L);
        when(userRepository.findOptionalByUsername("zhangsan")).thenReturn(null);
        doThrow(new BadRequestException("部门已停用", "departmentId", "部门已停用"))
                .when(departmentService)
                .requireEnabledDepartment(3L);

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("部门已停用");

        verify(userRepository, never()).insert(any());
    }

    // ── updateUser ──

    @Test
    @DisplayName("更新用户时用户不存在则拒绝")
    void updateUserShouldRejectIfNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                userService.updateUser(
                                        99L,
                                        new UpdateAuthenticationUserRequest(null, null, null, null),
                                        OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户不存在");
    }

    @Test
    @DisplayName("更新用户 displayName 为空时拒绝")
    void updateUserShouldRejectBlankDisplayName() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setDisplayName("张三");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(
                        () ->
                                userService.updateUser(
                                        10L,
                                        new UpdateAuthenticationUserRequest("", null, null, null),
                                        OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("显示名称不能为空");

        verify(userRepository, never()).update(any());
    }

    @Test
    @DisplayName("更新用户支持部分字段修改")
    void updateUserShouldSupportPartialUpdate() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setDisplayName("张三");
        user.setEmail("old@example.com");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest(null, "new@example.com", null, null),
                        OPERATOR_ID);

        assertThat(result.email()).isEqualTo("new@example.com");
        assertThat(result.displayName()).isEqualTo("张三"); // unchanged
    }

    @Test
    @DisplayName("更新用户时空白可选文本字段归一化为 null")
    void updateUserShouldNormalizeBlankOptionalTextFieldsToNull() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setDisplayName("张三");
        user.setEmail("old@example.com");
        user.setMobilePhone("13800138000");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest(null, "", "   ", null),
                        OPERATOR_ID);

        assertThat(result.email()).isNull();
        assertThat(result.mobilePhone()).isNull();
    }

    @Test
    @DisplayName("更新用户 enabled 字段")
    void updateUserShouldUpdateEnabled() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setEnabled(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest(null, null, null, false),
                        OPERATOR_ID);

        assertThat(result.enabled()).isFalse();
        verify(totpCredentialService).clearTransientState(10L);
    }

    @Test
    @DisplayName("空补丁不写用户，也不触发认证状态清理")
    void updateUserShouldAvoidNoopSideEffects() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        UpdateAuthenticationUserRequest.withoutDepartmentChange(
                                null, null, null, null),
                        OPERATOR_ID);

        assertThat(result.username()).isEqualTo("zhangsan");
        verify(userRepository, never()).update(any());
        verify(totpCredentialService, never()).clearTransientState(any());
    }

    @Test
    @DisplayName("更新用户可以设置所属部门")
    void updateUserShouldSetDepartment() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(departmentService.requireEnabledDepartment(3L)).thenReturn(department(3L, true));
        when(departmentService.getDepartment(3L)).thenReturn(department(3L, true));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest(null, null, null, null, 3L),
                        OPERATOR_ID);

        assertThat(result.departmentId()).isEqualTo(3L);
        assertThat(result.departmentCode()).isEqualTo("D003");
        verify(departmentService).requireEnabledDepartment(3L);
    }

    @Test
    @DisplayName("更新用户显式清空所属部门")
    void updateUserShouldClearDepartment() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setDepartmentId(3L);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest(null, null, null, null, null),
                        OPERATOR_ID);

        assertThat(result.departmentId()).isNull();
        assertThat(result.departmentCode()).isNull();
        assertThat(result.departmentName()).isNull();
    }

    // ── resetPassword ──

    @Test
    @DisplayName("重置密码时新密码为空则拒绝")
    void resetPasswordShouldRejectBlankPassword() {
        assertThatThrownBy(
                        () ->
                                userService.resetPassword(
                                        10L, new ResetPasswordRequest(""), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("新密码不能为空");

        verify(userRepository, never()).update(any());
    }

    @Test
    @DisplayName("重置密码时用户不存在则拒绝")
    void resetPasswordShouldRejectIfUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                userService.resetPassword(
                                        99L, new ResetPasswordRequest("new-secret"), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户不存在");
    }

    @Test
    @DisplayName("重置密码成功更新已加密密码")
    void resetPasswordShouldEncodeNewPassword() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-secret")).thenReturn("encoded-new");

        userService.resetPassword(10L, new ResetPasswordRequest("new-secret"), OPERATOR_ID);

        verify(passwordEncoder).encode("new-secret");
        verify(userRepository).update(any());
    }

    // ── saveUserRoles ──

    @Test
    @DisplayName("分配角色时用户不存在则拒绝")
    void saveUserRolesShouldRejectIfUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        99L, new SaveUserRolesRequest(List.of(1L)), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户不存在");
    }

    @Test
    @DisplayName("分配角色时角色不存在则拒绝")
    void saveUserRolesShouldRejectIfRoleNotFound() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(roleRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of(99L)), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("角色不存在");
    }

    @Test
    @DisplayName("分配角色时角色已停用则拒绝")
    void saveUserRolesShouldRejectIfRoleDisabled() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole role = disabledRole(1L, "审核员");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of(1L)), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("角色已停用");
    }

    @Test
    @DisplayName("分配角色成功覆盖已有绑定")
    void saveUserRolesShouldReplaceExistingBindings() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole role = enabledRole(1L, "管理员");
        AuthorizationUserRoleRelation relation = new AuthorizationUserRoleRelation();
        relation.setUserId(10L);
        relation.setRoleId(1L);

        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of(relation));
        when(roleRepository.findByIdIn(List.of(1L))).thenReturn(List.of(role));

        List<RoleSummary> result =
                userService.saveUserRoles(10L, new SaveUserRolesRequest(List.of(1L)), OPERATOR_ID);

        verify(userRoleRelationRepository).deleteByUserId(10L);
        verify(userRoleRelationRepository).insert(any());
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().roleName()).isEqualTo("管理员");
    }

    // ── listUserRoles ──

    @Test
    @DisplayName("查询用户角色时用户不存在则拒绝")
    void listUserRolesShouldRejectIfUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.listUserRoles(99L, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("用户不存在");
    }

    // ── 权限校验 ──

    @Test
    @DisplayName("用户管理目录仅要求 authentication:user:manage")
    void listUsersShouldRequireUserManagePermission() {
        @SuppressWarnings("unchecked")
        CursoredPage<AuthenticationUser> page = mock(CursoredPage.class);
        when(page.content()).thenReturn(List.of());
        when(page.numberOfElements()).thenReturn(0);
        when(page.hasTotals()).thenReturn(false);
        when(userRepository.filterBy(any(), any())).thenReturn(page);

        userService.listUsers(null, PageRequest.ofSize(100), OPERATOR_ID);

        verify(permissionService)
                .requirePermission(
                        OPERATOR_ID, AuthorizationPermissionCode.AUTHENTICATION_USER_MANAGE);
    }

    @Test
    @DisplayName("仅有数据范围管理权限仍不可读取用户管理目录")
    void listUsersShouldRejectDataScopeManager() {
        doThrowPermissionDenied();
        when(permissionService.hasPermission(
                        OPERATOR_ID, AuthorizationPermissionCode.ARCHIVE_DATA_SCOPE_MANAGE.code()))
                .thenReturn(true);

        assertThatThrownBy(() -> userService.listUsers(null, PageRequest.ofSize(100), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("权限不足");

        verify(userRepository, never()).filterBy(any(), any());
    }

    @Test
    @DisplayName("数据范围授权用户选项目录只返回必要身份字段")
    void listUserOptionsShouldReturnMinimalIdentityFields() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        user.setDisplayName("张三");
        user.setEmail("zhangsan@example.com");
        user.setMobilePhone("13800138000");
        user.setDepartmentId(3L);
        @SuppressWarnings("unchecked")
        CursoredPage<AuthenticationUser> page = mock(CursoredPage.class);
        when(page.content()).thenReturn(List.of(user));
        when(page.numberOfElements()).thenReturn(1);
        when(page.cursor(0)).thenReturn(PageRequest.Cursor.forKey(10L));
        when(page.hasPrevious()).thenReturn(false);
        when(page.hasNext()).thenReturn(false);
        when(page.hasTotals()).thenReturn(false);
        when(userRepository.filterBy(any(), any())).thenReturn(page);

        var result = userService.listUserOptions(PageRequest.ofSize(100), OPERATOR_ID);

        assertThat(result.items())
                .singleElement()
                .satisfies(
                        item -> {
                            assertThat(item.id()).isEqualTo(10L);
                            assertThat(item.username()).isEqualTo("zhangsan");
                            assertThat(item.displayName()).isEqualTo("张三");
                        });
        verify(permissionService)
                .requirePermission(
                        OPERATOR_ID, AuthorizationPermissionCode.ARCHIVE_DATA_SCOPE_MANAGE);
        verify(departmentService, never()).getDepartment(any());
    }

    @Test
    @DisplayName("用户选项目录仅接受 archive:data-scope:manage")
    void listUserOptionsShouldRequireDataScopeManagePermission() {
        doThrow(new BadRequestException("权限不足", null, "权限不足"))
                .when(permissionService)
                .requirePermission(
                        OPERATOR_ID, AuthorizationPermissionCode.ARCHIVE_DATA_SCOPE_MANAGE);

        assertThatThrownBy(() -> userService.listUserOptions(PageRequest.ofSize(100), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("权限不足");

        verify(userRepository, never()).filterBy(any(), any());
    }

    @Test
    @DisplayName("createUser 需要 authentication:user:manage 权限")
    void createUserShouldRequirePermission() {
        doThrowPermissionDenied();
        CreateAuthenticationUserRequest request =
                new CreateAuthenticationUserRequest("test", "pass", null, null, null);

        assertThatThrownBy(() -> userService.createUser(request, OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("权限不足");
    }

    @Test
    @DisplayName("saveUserRoles 需要 authentication:user:manage 权限")
    void saveUserRolesShouldRequirePermission() {
        doThrowPermissionDenied();

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of(1L)), OPERATOR_ID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("权限不足");
    }

    // ── 超级管理员权限边界 ──

    @Test
    @DisplayName("非超级管理员不能给用户分配超级管理员角色")
    void saveUserRolesShouldRejectAssigningSuperAdminByNonSuperAdmin() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of());
        when(roleRepository.findById(99L)).thenReturn(Optional.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:user:manage"));

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of(99L)), OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(userRoleRelationRepository, never()).deleteByUserId(any());
        verify(userRoleRelationRepository, never()).insert(any());
    }

    @Test
    @DisplayName("非超级管理员不能移除用户的超级管理员角色")
    void saveUserRolesShouldRejectRemovingSuperAdminByNonSuperAdmin() {
        AuthenticationUser user = userEntity(10L, "superadmin");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        AuthorizationUserRoleRelation relation = userRoleRelation(10L, 99L);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of(relation));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:user:manage"));

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of()), OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(userRoleRelationRepository, never()).deleteByUserId(any());
    }

    @Test
    @DisplayName("非超级管理员不能委派包含自身未持有权限的角色")
    void saveUserRolesShouldRejectDelegatingUnheldPermissions() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole privilegedRole = enabledRole(2L, "档案管理员");
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of());
        when(roleRepository.findById(2L)).thenReturn(Optional.of(privilegedRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:user:manage"));
        when(permissionService.listRolePermissionCodes(2L))
                .thenReturn(List.of("archive:item:delete"));

        assertThatThrownBy(
                        () ->
                                userService.saveUserRoles(
                                        10L, new SaveUserRolesRequest(List.of(2L)), OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(userRoleRelationRepository, never()).deleteByUserId(any());
        verify(userRoleRelationRepository, never()).insert(any());
    }

    @Test
    @DisplayName("非超级管理员可以保留普通用户已有角色并新增自身权限子集内的角色")
    void saveUserRolesShouldAllowKeepingExistingRoleAndAddingHeldPermissionRole() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole existingRole = enabledRole(2L, "档案管理员");
        AuthorizationRole newRole = enabledRole(3L, "只读员");
        AuthorizationUserRoleRelation existingRelation = userRoleRelation(10L, 2L);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of(existingRelation));
        when(roleRepository.findByIdIn(List.of(2L))).thenReturn(List.of(existingRole));
        when(roleRepository.findById(2L)).thenReturn(Optional.of(existingRole));
        when(roleRepository.findById(3L)).thenReturn(Optional.of(newRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);
        when(permissionService.listUserPermissionCodes(OPERATOR_ID))
                .thenReturn(List.of("authentication:user:manage", "archive:item:read"));
        when(permissionService.listRolePermissionCodes(2L))
                .thenReturn(List.of("archive:item:delete"));
        when(permissionService.listRolePermissionCodes(3L))
                .thenReturn(List.of("archive:item:read"));

        userService.saveUserRoles(10L, new SaveUserRolesRequest(List.of(2L, 3L)), OPERATOR_ID);

        verify(userRoleRelationRepository).deleteByUserId(10L);
        verify(userRoleRelationRepository, org.mockito.Mockito.times(2)).insert(any());
    }

    @Test
    @DisplayName("超级管理员可以给用户分配超级管理员角色")
    void saveUserRolesShouldAllowSuperAdminToAssignSuperAdmin() {
        AuthenticationUser user = userEntity(10L, "zhangsan");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        AuthorizationUserRoleRelation relation = userRoleRelation(10L, 99L);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRoleRelationRepository.findByUserId(10L)).thenReturn(List.of(), List.of(relation));
        when(roleRepository.findById(99L)).thenReturn(Optional.of(superAdminRole));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(true);

        List<RoleSummary> result =
                userService.saveUserRoles(10L, new SaveUserRolesRequest(List.of(99L)), OPERATOR_ID);

        verify(userRoleRelationRepository).deleteByUserId(10L);
        verify(userRoleRelationRepository).insert(any());
        assertThat(result).singleElement().extracting(RoleSummary::roleName).isEqualTo("超级管理员");
    }

    @Test
    @DisplayName("非超级管理员不能修改或停用超级管理员账号")
    void updateUserShouldRejectModifyingSuperAdminByNonSuperAdmin() {
        AuthenticationUser target = userEntity(10L, "superadmin");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(10L)).thenReturn(Optional.of(target));
        when(userRoleRelationRepository.findByUserId(10L))
                .thenReturn(List.of(userRoleRelation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);

        assertThatThrownBy(
                        () ->
                                userService.updateUser(
                                        10L,
                                        new UpdateAuthenticationUserRequest(
                                                null, null, null, false),
                                        OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(userRepository, never()).update(any());
    }

    @Test
    @DisplayName("超级管理员可以修改超级管理员账号")
    void updateUserShouldAllowSuperAdminToModifySuperAdmin() {
        AuthenticationUser target = userEntity(10L, "superadmin");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(10L)).thenReturn(Optional.of(target));
        when(userRoleRelationRepository.findByUserId(10L))
                .thenReturn(List.of(userRoleRelation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(true);
        when(userRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticationUserDto result =
                userService.updateUser(
                        10L,
                        new UpdateAuthenticationUserRequest("系统超管", null, null, null),
                        OPERATOR_ID);

        assertThat(result.displayName()).isEqualTo("系统超管");
        verify(userRepository).update(any());
    }

    @Test
    @DisplayName("非超级管理员不能重置超级管理员密码")
    void resetPasswordShouldRejectSuperAdminTargetByNonSuperAdmin() {
        AuthenticationUser target = userEntity(10L, "superadmin");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(10L)).thenReturn(Optional.of(target));
        when(userRoleRelationRepository.findByUserId(10L))
                .thenReturn(List.of(userRoleRelation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(false);

        assertThatThrownBy(
                        () ->
                                userService.resetPassword(
                                        10L, new ResetPasswordRequest("new-secret"), OPERATOR_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(
                        ex ->
                                assertThat(((ResponseStatusException) ex).getStatusCode())
                                        .isEqualTo(HttpStatus.FORBIDDEN));

        verify(userRepository, never()).update(any());
        verify(totpCredentialService, never()).clearTransientState(any());
    }

    @Test
    @DisplayName("超级管理员可以重置超级管理员密码")
    void resetPasswordShouldAllowSuperAdminOperator() {
        AuthenticationUser target = userEntity(10L, "superadmin");
        AuthorizationRole superAdminRole =
                enabledRole(99L, AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME);
        when(userRepository.findById(10L)).thenReturn(Optional.of(target));
        when(userRoleRelationRepository.findByUserId(10L))
                .thenReturn(List.of(userRoleRelation(10L, 99L)));
        when(roleRepository.findByIdIn(List.of(99L))).thenReturn(List.of(superAdminRole));
        when(permissionService.isSuperAdmin(OPERATOR_ID)).thenReturn(true);
        when(passwordEncoder.encode("new-secret")).thenReturn("encoded-new");

        userService.resetPassword(10L, new ResetPasswordRequest("new-secret"), OPERATOR_ID);

        verify(userRepository).update(any());
        verify(totpCredentialService).clearTransientState(10L);
    }

    // ── 辅助方法 ──

    private static AuthorizationUserRoleRelation userRoleRelation(Long userId, Long roleId) {
        AuthorizationUserRoleRelation relation = new AuthorizationUserRoleRelation();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }

    private void doThrowPermissionDenied() {
        doThrow(new BadRequestException("权限不足", null, "权限不足"))
                .when(permissionService)
                .requirePermission(
                        OPERATOR_ID, AuthorizationPermissionCode.AUTHENTICATION_USER_MANAGE);
    }

    private static AuthenticationUser userEntity(Long id, String username) {
        AuthenticationUser user = new AuthenticationUser();
        user.setId(id);
        user.setUsername(username);
        user.setPassword("encoded");
        user.setDisplayName(username);
        user.setEnabled(true);
        user.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        user.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return user;
    }

    private static AuthorizationRole enabledRole(Long id, String roleName) {
        AuthorizationRole role = new AuthorizationRole();
        role.setId(id);
        role.setRoleName(roleName);
        role.setEnabled(true);
        return role;
    }

    private static AuthorizationRole disabledRole(Long id, String roleName) {
        AuthorizationRole role = enabledRole(id, roleName);
        role.setEnabled(false);
        return role;
    }

    private static OrganizationDepartmentResponse department(Long id, boolean enabled) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 0, 0);
        return new OrganizationDepartmentResponse(id, "D003", "档案部", null, enabled, 0, now, now);
    }
}
