package github.luckygc.am.module.authorization.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.module.authorization.AuthorizationRole;
import github.luckygc.am.module.authorization.AuthorizationUserRoleRelation;
import github.luckygc.am.module.authorization.repository.AuthorizationRoleDataRepository;
import github.luckygc.am.module.authorization.repository.AuthorizationUserRoleRelationDataRepository;

/** 用户角色关系的跨模块读写入口；调用用例负责用户存在性与操作权限。 */
@Service
public class AuthorizationUserRoleService {

    private final AuthorizationRoleDataRepository roleRepository;
    private final AuthorizationUserRoleRelationDataRepository relationRepository;

    public AuthorizationUserRoleService(
            AuthorizationRoleDataRepository roleRepository,
            AuthorizationUserRoleRelationDataRepository relationRepository) {
        this.roleRepository = roleRepository;
        this.relationRepository = relationRepository;
    }

    @Transactional(readOnly = true)
    public Optional<AuthorizationRole> findRole(Long roleId) {
        return roleRepository.findById(roleId);
    }

    @Transactional(readOnly = true)
    public List<AuthorizationRole> listUserRoles(Long userId) {
        List<Long> roleIds =
                relationRepository.findByUserId(userId).stream()
                        .map(AuthorizationUserRoleRelation::getRoleId)
                        .distinct()
                        .toList();
        return roleIds.isEmpty() ? List.of() : roleRepository.findByIdIn(roleIds);
    }

    /** 保留关系顺序，认证授权与数据范围计算共用同一角色有效性来源。 */
    @Transactional(readOnly = true)
    public List<AuthorizationRole> listAssignedRoles(Long userId) {
        return listAssignedRolesInternal(userId);
    }

    /** 检查目标用户是否持久化持有已启用的超级管理员角色，不受调用方令牌 scope 影响。 */
    @Transactional(readOnly = true)
    public boolean hasSuperAdminRole(Long userId) {
        return listAssignedRolesInternal(userId).stream()
                .anyMatch(AuthorizationUserRoleService::isEnabledSuperAdmin);
    }

    @Transactional
    public void replaceUserRoles(
            Long userId,
            List<Long> roleIds,
            boolean operatorIsSuperAdmin,
            Set<String> operatorPermissions,
            Function<Long, List<String>> rolePermissionsLookup) {
        List<AuthorizationRole> currentRoles = listAssignedRolesInternal(userId);
        if (!operatorIsSuperAdmin
                && currentRoles.stream()
                        .anyMatch(AuthorizationUserRoleService::isEnabledSuperAdmin)) {
            throw forbidden();
        }
        List<AuthorizationRole> targetRoles = resolveEnabledRoles(roleIds);
        if (!operatorIsSuperAdmin) {
            enforceDelegationBoundary(
                    currentRoles, targetRoles, operatorPermissions, rolePermissionsLookup);
        }
        relationRepository.deleteByUserId(userId);
        for (AuthorizationRole role : targetRoles) {
            insertRelation(userId, role.getId());
        }
    }

    /** 启动初始化按已有角色名幂等授权，保留未配置角色的忽略语义。 */
    @Transactional
    public void grantConfiguredRole(Long userId, String roleName) {
        AuthorizationRole role = roleRepository.findOptionalByRoleName(roleName);
        if (role == null
                || relationRepository.findByUserId(userId).stream()
                        .anyMatch(relation -> role.getId().equals(relation.getRoleId()))) {
            return;
        }
        insertRelation(userId, role.getId());
    }

    private List<AuthorizationRole> listAssignedRolesInternal(Long userId) {
        List<Long> roleIds =
                relationRepository.findByUserId(userId).stream()
                        .map(AuthorizationUserRoleRelation::getRoleId)
                        .toList();
        if (roleIds.isEmpty()) {
            return List.of();
        }
        Map<Long, AuthorizationRole> rolesById =
                roleRepository.findByIdIn(roleIds.stream().distinct().toList()).stream()
                        .collect(Collectors.toMap(AuthorizationRole::getId, Function.identity()));
        return roleIds.stream().map(rolesById::get).filter(java.util.Objects::nonNull).toList();
    }

    private List<AuthorizationRole> resolveEnabledRoles(List<Long> roleIds) {
        List<AuthorizationRole> roles = new ArrayList<>();
        for (Long roleId : new LinkedHashSet<>(roleIds)) {
            AuthorizationRole role =
                    roleRepository
                            .findById(roleId)
                            .orElseThrow(
                                    () ->
                                            new BadRequestException(
                                                    "角色不存在", "roleIds", "角色 " + roleId + " 不存在"));
            if (!role.isEnabled()) {
                throw new BadRequestException(
                        "角色已停用", "roleIds", "角色 " + role.getRoleName() + " 已停用");
            }
            roles.add(role);
        }
        return roles;
    }

    private void enforceDelegationBoundary(
            List<AuthorizationRole> currentRoles,
            List<AuthorizationRole> targetRoles,
            Set<String> operatorPermissions,
            Function<Long, List<String>> rolePermissionsLookup) {
        Set<Long> currentRoleIds =
                currentRoles.stream().map(AuthorizationRole::getId).collect(Collectors.toSet());
        for (AuthorizationRole role : targetRoles) {
            if (AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME.equals(role.getRoleName())) {
                throw forbidden();
            }
            if (!currentRoleIds.contains(role.getId())) {
                List<String> rolePermissions = rolePermissionsLookup.apply(role.getId());
                if (!operatorPermissions.containsAll(rolePermissions)) {
                    throw forbidden();
                }
            }
        }
    }

    private static boolean isEnabledSuperAdmin(AuthorizationRole role) {
        return role.isEnabled()
                && AuthorizationPermissionService.SUPER_ADMIN_ROLE_NAME.equals(role.getRoleName());
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "权限不足");
    }

    private void insertRelation(Long userId, Long roleId) {
        AuthorizationUserRoleRelation relation = new AuthorizationUserRoleRelation();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        relationRepository.insert(relation);
    }
}
