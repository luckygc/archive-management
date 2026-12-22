import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/vue";
import ElementPlus from "element-plus";
import { afterEach, describe, expect, it } from "vite-plus/test";

import { assertAllFormControlsNamed } from "@/test/accessibility";
import ArchiveAdvancedQueryPanel from "./ArchiveAdvancedQueryPanel.vue";
import ArchiveQueryConditionRow from "./ArchiveQueryConditionRow.vue";
import ArchiveQueryValueInput from "./ArchiveQueryValueInput.vue";

afterEach(cleanup);

describe("ArchiveAdvancedQueryPanel", () => {
    it("未选择分类时阻止提交", async () => {
        const view = render(ArchiveAdvancedQueryPanel, {
            props: {
                modelValue: { conditions: [], relatedGroups: [] },
                categories: [],
                fields: [],
                relatedCategories: [],
                relatedFieldsByCategory: new Map(),
                showKeyword: true,
            },
            global: { plugins: [ElementPlus] },
        });

        await fireEvent.click(screen.getByRole("button", { name: "查询" }));
        await Promise.resolve();

        expect(view.emitted("submit")).toBeUndefined();
    });

    it("添加了未选择字段的条件时阻止提交", async () => {
        const view = render(ArchiveAdvancedQueryPanel, {
            props: {
                modelValue: { categoryId: 1, conditions: [{ op: "EQ" }], relatedGroups: [] },
                categories: [{ id: 1, categoryName: "文书档案" }] as never,
                fields: [],
                relatedCategories: [],
                relatedFieldsByCategory: new Map(),
                showKeyword: true,
            },
            global: { plugins: [ElementPlus] },
        });

        await fireEvent.click(screen.getByRole("button", { name: "查询" }));
        await Promise.resolve();

        expect(view.emitted("submit")).toBeUndefined();
    });

    it("必填项完整时提交查询", async () => {
        const view = render(ArchiveAdvancedQueryPanel, {
            props: {
                modelValue: { categoryId: 1, conditions: [], relatedGroups: [] },
                categories: [{ id: 1, categoryName: "文书档案" }] as never,
                fields: [],
                relatedCategories: [],
                relatedFieldsByCategory: new Map(),
                showKeyword: true,
            },
            global: { plugins: [ElementPlus] },
        });

        await fireEvent.click(screen.getByRole("button", { name: "查询" }));

        await waitFor(() => expect(view.emitted("submit")).toHaveLength(1));
    });
});

describe("ArchiveQueryValueInput", () => {
    it("按照字段类型使用数字与日期输入控件并透传可访问名称", async () => {
        const view = render(ArchiveQueryValueInput, {
            props: {
                field: { fieldType: "DECIMAL", decimalScale: 3 } as never,
                placeholder: "查询值",
            },
            global: { plugins: [ElementPlus] },
        });
        expect(screen.getByRole("spinbutton", { name: "查询值" })).toBeInTheDocument();
        assertAllFormControlsNamed(view.container);

        await view.rerender({
            field: { fieldType: "DATE" } as never,
            placeholder: "查询值",
            ariaLabel: "归档日期",
        });

        await waitFor(() => expect(screen.getByRole("combobox", { name: "归档日期" })).toBeInTheDocument());
        expect(screen.queryByRole("spinbutton")).not.toBeInTheDocument();
        assertAllFormControlsNamed(view.container);

        await view.rerender({
            field: { fieldType: "TEXT" } as never,
            placeholder: "查询值",
            ariaLabel: "文号查询值",
        });

        await waitFor(() => expect(screen.getByRole("textbox", { name: "文号查询值" })).toBeInTheDocument());
        assertAllFormControlsNamed(view.container);
    });
});

describe("ArchiveQueryConditionRow", () => {
    it("为字段、操作符、区间值及空值占位控件提供编程式可访问名称", async () => {
        const fields = [
            { fieldCode: "title", fieldName: "题名", fieldType: "TEXT" },
        ] as never;
        const view = render(ArchiveQueryConditionRow, {
            props: {
                fields,
                modelValue: { fieldCode: "title", op: "EQ", value: "" },
                fieldPath: "conditions.0.fieldCode",
                deleteLabel: "删除条件",
            },
            global: { plugins: [ElementPlus] },
        });

        expect(screen.getByRole("combobox", { name: "字段" })).toBeInTheDocument();
        expect(screen.getByRole("combobox", { name: "操作符" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "查询值" })).toBeInTheDocument();
        assertAllFormControlsNamed(view.container);

        await view.rerender({
            fields,
            modelValue: { fieldCode: "title", op: "BETWEEN", startValue: "", endValue: "" },
            fieldPath: "conditions.0.fieldCode",
            deleteLabel: "删除条件",
        });

        expect(screen.getByRole("textbox", { name: "开始值" })).toBeInTheDocument();
        expect(screen.getByRole("textbox", { name: "结束值" })).toBeInTheDocument();
        assertAllFormControlsNamed(view.container);

        await view.rerender({
            fields,
            modelValue: { fieldCode: "title", op: "IS_EMPTY" },
            fieldPath: "conditions.0.fieldCode",
            deleteLabel: "删除条件",
        });

        expect(screen.getByRole("textbox", { name: "无需输入值" })).toBeDisabled();
        assertAllFormControlsNamed(view.container);
    });
});
