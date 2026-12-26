import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/vue";
import ElementPlus from "element-plus";
import { createPinia, setActivePinia } from "pinia";
import { defineComponent, ref } from "vue";
import { afterEach, beforeEach, describe, expect, it, vi } from "vite-plus/test";

import AccessTokenCallsPage from "@/pages/access-token-calls/AccessTokenCallsPage.vue";
import ArchiveCategoryScopeDialog from "@/pages/archive-categories/ArchiveCategoryScopeDialog.vue";
import ArchiveDataScopesPage from "@/pages/archive-data-scopes/ArchiveDataScopesPage.vue";
import ArchiveItemResourcesDrawer from "@/pages/archive-items/ArchiveItemResourcesDrawer.vue";
import ArchiveRuleEditorDialog from "@/pages/archive-rules/ArchiveRuleEditorDialog.vue";
import ArchiveRulesList from "@/pages/archive-rules/ArchiveRulesList.vue";
import AuthenticationEventsPage from "@/pages/authentication-events/AuthenticationEventsPage.vue";
import AuthenticationUsersPage from "@/pages/authentication-users/AuthenticationUsersPage.vue";
import AuthorizationManagementPage from "@/pages/authorization-management/AuthorizationManagementPage.vue";
import AuthorizationRolesPage from "@/pages/authorization-roles/AuthorizationRolesPage.vue";
import IntakePackageDetailDialog from "@/pages/intake/IntakePackageDetailDialog.vue";
import ServiceAccountsPage from "@/pages/service-accounts/ServiceAccountsPage.vue";
import { usePermissionStore } from "@/stores/permissionStore";
import { assertAllFormControlsNamed } from "./accessibility";

const apiMocks = vi.hoisted(() => ({
    listAuthenticationEvents: vi.fn(),
    listAccessTokenCalls: vi.fn(),
    listServiceAccounts: vi.fn(),
    listServiceAccountTokens: vi.fn(),
    listAuthenticationUserOptions: vi.fn(),
    listAuthenticationUsers: vi.fn(),
    getAuthenticationUser: vi.fn(),
    listAuthorizationRoles: vi.fn(),
    listAuthorizationPermissions: vi.fn(),
    getRolePermissions: vi.fn(),
    getCurrentUserPermissions: vi.fn(),
    listOrganizationDepartments: vi.fn(),
    listArchiveDataScopes: vi.fn(),
    getRoleArchiveDataScopes: vi.fn(),
    listArchiveFondsCategoryScopes: vi.fn(),
    getArchiveRuntimeFields: vi.fn(),
}));

vi.mock("@archive-management/frontend-core/api", async (importOriginal) => {
    const actual = await importOriginal<typeof import("@archive-management/frontend-core/api")>();
    return { ...actual, listAuthenticationEvents: apiMocks.listAuthenticationEvents };
});
vi.mock("@/shared/api/service-account", () => ({
    listAccessTokenCalls: apiMocks.listAccessTokenCalls,
    listServiceAccounts: apiMocks.listServiceAccounts,
    listServiceAccountTokens: apiMocks.listServiceAccountTokens,
    createServiceAccount: vi.fn(),
    deleteServiceAccount: vi.fn(),
    issueServiceAccountToken: vi.fn(),
    replaceServiceAccountRoles: vi.fn(),
    revokeAccessToken: vi.fn(),
    updateServiceAccount: vi.fn(),
}));
vi.mock("@/shared/api/authentication", () => ({
    listAuthenticationUserOptions: apiMocks.listAuthenticationUserOptions,
    listAuthenticationUsers: apiMocks.listAuthenticationUsers,
    getAuthenticationUser: apiMocks.getAuthenticationUser,
    createAuthenticationUser: vi.fn(),
    resetAuthenticationUserPassword: vi.fn(),
    saveAuthenticationUserRoles: vi.fn(),
    updateAuthenticationUser: vi.fn(),
}));
vi.mock("@/shared/api/authorization", () => ({
    listAuthorizationRoles: apiMocks.listAuthorizationRoles,
    listAuthorizationPermissions: apiMocks.listAuthorizationPermissions,
    getRolePermissions: apiMocks.getRolePermissions,
    getCurrentUserPermissions: apiMocks.getCurrentUserPermissions,
    listArchiveDataScopes: apiMocks.listArchiveDataScopes,
    getRoleArchiveDataScopes: apiMocks.getRoleArchiveDataScopes,
    getUserArchiveDataScopes: vi.fn(),
    getDepartmentArchiveDataScopes: vi.fn(),
    saveRolePermissions: vi.fn(),
    saveRoleArchiveDataScopes: vi.fn(),
    saveUserArchiveDataScopes: vi.fn(),
    saveDepartmentArchiveDataScopes: vi.fn(),
    createAuthorizationRole: vi.fn(),
    updateAuthorizationRole: vi.fn(),
    deleteAuthorizationRole: vi.fn(),
}));
vi.mock("@/shared/api/organization", () => ({
    listOrganizationDepartments: apiMocks.listOrganizationDepartments,
}));
vi.mock("@/shared/api/archive-metadata", () => ({
    listArchiveFondsCategoryScopes: apiMocks.listArchiveFondsCategoryScopes,
    saveArchiveFondsCategoryScopes: vi.fn(),
    listArchiveFonds: vi.fn().mockResolvedValue({ items: [] }),
    listArchiveCategories: vi.fn().mockResolvedValue({ items: [] }),
    listArchiveSecurityLevels: vi.fn().mockResolvedValue({ items: [] }),
    listArchiveRetentionPeriods: vi.fn().mockResolvedValue({ items: [] }),
    listArchiveFields: vi.fn().mockResolvedValue({ items: [] }),
}));
vi.mock("@/shared/api/intake", () => ({
    getArchiveIntakePackage: vi.fn().mockResolvedValue({
        id: 1,
        packageCode: "PKG-001",
        status: "PENDING_REVIEW",
        originalFileName: "pkg.zip",
        formatProfile: "DEFAULT",
        contentLength: 1024,
        itemCount: 1,
        electronicFileCount: 1,
        electronicFileBytes: 512,
        sha256: "abc",
        validations: [],
        generatedItems: [],
    }),
    acceptArchiveIntakePackage: vi.fn(),
    rejectArchiveIntakePackage: vi.fn(),
    downloadArchiveIntakePackage: vi.fn(),
}));
vi.mock("@/shared/api/archive-rules", () => ({
    getArchiveRuntimeFields: apiMocks.getArchiveRuntimeFields,
    createArchiveRuntimeDefinition: vi.fn(),
    updateArchiveRuntimeDefinition: vi.fn(),
}));

beforeEach(() => {
    apiMocks.listAuthenticationEvents.mockResolvedValue({ items: [], total: 0, prev: null, next: null });
    apiMocks.listAccessTokenCalls.mockResolvedValue({ items: [], total: 0, prev: null, next: null });
    apiMocks.listServiceAccounts.mockResolvedValue({
        items: [{ id: 1, name: "同步机器人", ownerUserId: 1, ownerDisplayName: "张三", status: "ACTIVE", roleIds: [], createdAt: "2026-07-03T00:00:00" }],
        total: 1,
        prev: null,
        next: null,
    });
    apiMocks.listServiceAccountTokens.mockResolvedValue({ items: [] });
    apiMocks.listAuthenticationUserOptions.mockResolvedValue({ items: [] });
    apiMocks.listAuthenticationUsers.mockResolvedValue({
        items: [{ id: 7, username: "zhangsan", displayName: "张三", enabled: true, createdAt: "2026-07-03T00:00:00" }],
    });
    apiMocks.getAuthenticationUser.mockResolvedValue({ id: 7, username: "zhangsan", displayName: "张三", roles: [] });
    apiMocks.listAuthorizationRoles.mockResolvedValue({
        items: [{ id: 2, roleName: "档案管理员", enabled: true, createdAt: "2026-07-03T00:00:00" }],
    });
    apiMocks.listAuthorizationPermissions.mockResolvedValue({
        items: [{ permissionCode: "archive:item:read", permissionName: "读取档案", moduleCode: "archive" }],
    });
    apiMocks.getRolePermissions.mockResolvedValue({ roleId: 2, permissionCodes: [] });
    apiMocks.getCurrentUserPermissions.mockResolvedValue({
        permissionCodes: ["authorization:permission:manage", "archive:data-scope:manage"],
        superAdmin: false,
    });
    apiMocks.listOrganizationDepartments.mockResolvedValue({ items: [] });
    apiMocks.listArchiveDataScopes.mockResolvedValue({ items: [] });
    apiMocks.getRoleArchiveDataScopes.mockResolvedValue({ roleId: 2, scopeIds: [] });
    apiMocks.listArchiveFondsCategoryScopes.mockResolvedValue({ items: [{ categoryId: 1, sortOrder: 1 }] });
    apiMocks.getArchiveRuntimeFields.mockResolvedValue({
        fields: [{ fieldCode: "metadata.title", fieldName: "题名", dataType: "TEXT", writable: true }],
    });
});

afterEach(() => {
    cleanup();
    vi.clearAllMocks();
});

describe("管理端表单与筛选控件可访问名称", () => {
    it("认证审计与调用审计紧凑筛选栏所有控件均具备可访问名称", async () => {
        const eventsView = render(AuthenticationEventsPage, { global: { plugins: [ElementPlus] } });
        expect(screen.getByRole("combobox", { name: "事件类型" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "账号" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "关键字" })).toBeInTheDocument();
        expect(screen.getAllByLabelText("发生时间范围").length).toBeGreaterThanOrEqual(2);
        assertAllFormControlsNamed(eventsView.container);
        cleanup();

        const callsView = render(AccessTokenCallsPage, { global: { plugins: [ElementPlus] } });
        expect(screen.getByRole("textbox", { name: "服务账号 ID" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "令牌 ID" })).toBeInTheDocument();
        assertAllFormControlsNamed(callsView.container);
    });

    it("授权管理、用户管理与角色管理控件具备编程式标签", async () => {
        const pinia = createPinia();
        setActivePinia(pinia);
        await usePermissionStore().fetchSummary();
        const authView = render(AuthorizationManagementPage, {
            global: { plugins: [ElementPlus, pinia] },
        });
        expect(screen.getByRole("combobox", { name: "搜索并选择角色" })).toBeInTheDocument();
        assertAllFormControlsNamed(authView.container);
        cleanup();

        render(AuthenticationUsersPage, { global: { plugins: [ElementPlus] } });
        expect(screen.getByRole("textbox", { name: "搜索用户名或显示名称" })).toBeInTheDocument();
        await fireEvent.click(await screen.findByRole("button", { name: "角色" }));
        expect(await screen.findByLabelText("角色")).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
        cleanup();

        render(AuthorizationRolesPage, { global: { plugins: [ElementPlus] } });
        await fireEvent.click(await screen.findByRole("button", { name: "权限" }));
        expect(await screen.findByLabelText("功能权限")).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
    });

    it("服务账号弹窗、电子文件抽屉与全宗分类范围弹窗控件均已标注", async () => {
        render(ServiceAccountsPage, { global: { plugins: [ElementPlus] } });
        await fireEvent.click(await screen.findByRole("button", { name: "角色" }));
        expect(await screen.findByRole("combobox", { name: "绑定角色" })).toBeInTheDocument();
        await fireEvent.click(screen.getByRole("button", { name: "取消" }));
        await fireEvent.click(screen.getByRole("button", { name: "令牌" }));
        expect(await screen.findByRole("textbox", { name: "令牌名称" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "权限点" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
        cleanup();

        render(ArchiveItemResourcesDrawer, {
            props: {
                state: { archiveItemId: 1, activeKey: "files" },
                loading: false,
                fileForm: { usageType: "", displayOrder: 1 },
                files: [],
                audits: [],
                canCreateFile: true,
                canDeleteFile: false,
                canDownloadFile: false,
                canReadRelation: false,
                canUpdateRelation: false,
                uploading: false,
            },
            global: { plugins: [ElementPlus] },
        });
        expect(await screen.findByRole("textbox", { name: "用途" })).toBeInTheDocument();
        expect(screen.getByRole("spinbutton", { name: "顺序" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
        cleanup();

        render(
            defineComponent({
                components: { ArchiveCategoryScopeDialog },
                setup() {
                    const dialogRef = ref<{ show: () => Promise<void> }>();
                    return {
                        dialogRef,
                        fonds: [{ id: 1, fondsCode: "F001", fondsName: "测试全宗", enabled: true }],
                        categories: [{ id: 1, categoryName: "文书档案", enabled: true }],
                    };
                },
                template: `
                    <button @click="dialogRef?.show()">打开范围</button>
                    <ArchiveCategoryScopeDialog ref="dialogRef" :fonds="fonds" :categories="categories" />
                `,
            }),
            { global: { plugins: [ElementPlus] } },
        );
        await fireEvent.click(screen.getByRole("button", { name: "打开范围" }));
        expect(await screen.findByRole("combobox", { name: "第 1 项分类" })).toBeInTheDocument();
        expect(screen.getByRole("spinbutton", { name: "第 1 项排序" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
    });

    it("数据范围抽屉开关与接收信息包复核说明具备可见标签", async () => {
        const pinia = createPinia();
        setActivePinia(pinia);
        await usePermissionStore().fetchSummary();
        render(ArchiveDataScopesPage, { global: { plugins: [ElementPlus, pinia] } });
        await fireEvent.click(screen.getByRole("button", { name: "新建范围" }));
        expect(await screen.findByRole("switch", { name: "启用" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
        cleanup();

        const intakeView = render(IntakePackageDetailDialog, {
            props: { modelValue: false, packageId: 1, refreshHistory: async () => undefined },
            global: { plugins: [ElementPlus] },
        });
        await intakeView.rerender({
            modelValue: true,
            packageId: 1,
            refreshHistory: async () => undefined,
        });
        expect(await screen.findByRole("textbox", { name: "复核说明" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
    });

    it("规则列表行开关包含规则名，规则编辑器动作控件具备行级标签", async () => {
        const listView = render(ArchiveRulesList, {
            props: {
                definitions: [
                    {
                        id: 1,
                        definitionCode: "archive-no-required",
                        definitionName: "档号必填",
                        definitionKind: "CONSTRAINT",
                        triggerPoint: "ITEM_BEFORE_CREATE",
                        priority: 10,
                        conditionJson: {},
                        constraintAction: "REJECT",
                        status: "PUBLISHED",
                        enabled: true,
                        actions: [],
                    },
                ] as never,
                loading: false,
            },
            global: { plugins: [ElementPlus] },
        });
        expect(screen.getByRole("switch", { name: "启用规则 档号必填" })).toBeInTheDocument();
        expect(screen.getByRole("combobox", { name: "状态" })).toBeInTheDocument();
        expect(screen.getByRole("combobox", { name: "触发点" })).toBeInTheDocument();
        assertAllFormControlsNamed(listView.container);
        cleanup();

        render(ArchiveRuleEditorDialog, {
            props: { modelValue: true },
            global: { plugins: [ElementPlus] },
        });
        await fireEvent.click(await screen.findByText("规则"));
        await fireEvent.click(screen.getByRole("button", { name: "添加动作" }));
        await waitFor(() =>
            expect(screen.getByRole("combobox", { name: "动作 1 类型" })).toBeInTheDocument(),
        );
        expect(screen.getByRole("textbox", { name: "用户可见消息（动作 1）" })).toBeInTheDocument();
        assertAllFormControlsNamed(document.body);
    });
});
