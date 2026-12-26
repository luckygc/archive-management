import { cleanup, render, screen } from "@testing-library/vue";
import ElementPlus from "element-plus";
import { defineComponent, nextTick, ref } from "vue";
import { afterEach, describe, expect, it } from "vite-plus/test";

import { assertAllFormControlsNamed } from "@/test/accessibility";
import AmAccessibleField from "./AmAccessibleField.vue";

afterEach(cleanup);

describe("AmAccessibleField", () => {
    it("默认模式渲染可见 el-form-item 标签并与输入控件关联", async () => {
        const view = render(
            defineComponent({
                components: { AmAccessibleField },
                setup: () => ({ value: ref("") }),
                template: `
                    <el-form label-position="top">
                        <AmAccessibleField label="功能权限">
                            <el-input v-model="value" placeholder="输入权限" />
                        </AmAccessibleField>
                    </el-form>
                `,
            }),
            { global: { plugins: [ElementPlus] } },
        );

        await nextTick();
        expect(screen.getByText("功能权限")).toBeVisible();
        expect(screen.getByRole("textbox", { name: "功能权限" })).toBeInTheDocument();
        assertAllFormControlsNamed(view.container);
    });

    it("紧凑模式隐藏可见标签并通过插槽透传 ariaLabel", () => {
        const view = render(
            defineComponent({
                components: { AmAccessibleField },
                setup: () => ({ value: ref("") }),
                template: `
                    <el-form :inline="true">
                        <AmAccessibleField label="账号" hide-label>
                            <template #default="{ ariaLabel }">
                                <el-input v-model="value" placeholder="账号" :aria-label="ariaLabel" />
                            </template>
                        </AmAccessibleField>
                    </el-form>
                `,
            }),
            { global: { plugins: [ElementPlus] } },
        );

        expect(screen.queryByText("账号")).not.toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "账号" })).toBeInTheDocument();
        assertAllFormControlsNamed(view.container);
    });
});
