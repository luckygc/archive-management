import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

import { cleanup, fireEvent, render, screen, within } from "@testing-library/vue";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { h, type Component } from "vue";

import AmDataTable from "./AmDataTable.vue";
import type { AmDataTableColumn } from "./types";

const tableCss = readFileSync(
    resolve(dirname(fileURLToPath(import.meta.url)), "AmDataTable.css"),
    "utf8",
);

const TestDataTable = AmDataTable as Component;

type ExampleRow = {
    id: number;
    group: string;
    score: number;
    children?: ExampleRow[];
};

const columns: AmDataTableColumn<ExampleRow>[] = [
    { key: "group", label: "分组", sortable: true },
    { key: "score", label: "分数", sortable: true, align: "right" },
];

afterEach(cleanup);

describe("AmDataTable", () => {
    it("渲染业务单元格、空状态和加载状态", async () => {
        const view = render(TestDataTable, {
            props: {
                columns,
                data: [{ id: 1, group: "甲", score: 90 }],
                rowKey: "id",
            },
            slots: {
                "cell-score": ({ row }: { row: ExampleRow }) => `得分 ${row.score}`,
            },
        });

        expect(screen.getByText("得分 90")).toBeInTheDocument();

        await view.rerender({ columns, data: [], rowKey: "id", emptyText: "暂无结果" });
        expect(screen.getByText("暂无结果")).toBeInTheDocument();

        await view.rerender({ columns, data: [], rowKey: "id", loading: true });
        expect(screen.getByText("正在加载…")).toBeInTheDocument();
        expect(screen.queryByText("暂无结果")).not.toBeInTheDocument();
    });

    it("支持带优先级的本地多列排序", async () => {
        render(TestDataTable, {
            props: {
                columns,
                data: [
                    { id: 1, group: "乙", score: 2 },
                    { id: 2, group: "甲", score: 2 },
                    { id: 3, group: "甲", score: 1 },
                ],
                rowKey: "id",
            },
        });

        await fireEvent.click(screen.getByRole("button", { name: /^分组，未排序/ }));
        await fireEvent.click(screen.getByRole("button", { name: /^分数，未排序/ }), {
            shiftKey: true,
        });

        const rows = screen.getAllByRole("row").slice(1);
        expect(rows.map((row) => within(row).getAllByRole("cell")[1]?.textContent)).toEqual([
            "1",
            "2",
            "2",
        ]);
        expect(screen.getAllByText(/^[12]$/).length).toBeGreaterThanOrEqual(5);
    });

    it("远程排序只发送状态而不重排当前页", async () => {
        const view = render(TestDataTable, {
            props: {
                columns,
                data: [
                    { id: 1, group: "乙", score: 2 },
                    { id: 2, group: "甲", score: 1 },
                ],
                rowKey: "id",
                sortMode: "manual",
            },
        });

        await fireEvent.click(screen.getByRole("button", { name: /^分组，未排序/ }));

        expect(view.emitted().sortingChange).toEqual([[[{ id: "group", desc: false }]]]);
        const rows = screen.getAllByRole("row").slice(1);
        expect(within(rows[0]!).getAllByRole("cell")[0]).toHaveTextContent("乙");
    });

    it("按层级展开和收起子行", async () => {
        render(TestDataTable, {
            props: {
                columns,
                data: [
                    {
                        id: 1,
                        group: "父级",
                        score: 2,
                        children: [{ id: 2, group: "子级", score: 1 }],
                    },
                ],
                rowKey: "id",
                childrenKey: "children",
                sortMode: "none",
            },
        });

        expect(screen.queryByText("子级")).not.toBeInTheDocument();
        await fireEvent.click(screen.getByRole("button", { name: "展开父级" }));
        expect(screen.getByText("子级")).toBeInTheDocument();
        await fireEvent.click(screen.getByRole("button", { name: "收起父级" }));
        expect(screen.queryByText("子级")).not.toBeInTheDocument();
    });

    it("异步收到树数据后保持默认全部展开", async () => {
        const view = render(TestDataTable, {
            props: {
                columns,
                data: [],
                rowKey: "id",
                childrenKey: "children",
                defaultExpandAll: true,
                sortMode: "none",
            },
        });

        await view.rerender({
            columns,
            data: [
                {
                    id: 1,
                    group: "父级",
                    score: 2,
                    children: [{ id: 2, group: "子级", score: 1 }],
                },
            ],
            rowKey: "id",
            childrenKey: "children",
            defaultExpandAll: true,
            sortMode: "none",
        });

        expect(await screen.findByText("子级")).toBeInTheDocument();
    });

    it("滚动视口支持键盘聚焦并暴露 region 角色与可访问名称", async () => {
        const view = render(TestDataTable, {
            props: {
                columns,
                data: [{ id: 1, group: "甲", score: 90 }],
                rowKey: "id",
            },
        });

        const viewport = screen.getByRole("region", { name: "数据表格" });
        expect(viewport).toHaveClass("am-data-table__viewport");
        expect(viewport).toHaveAttribute("tabindex", "0");

        await view.rerender({
            columns,
            data: [{ id: 1, group: "甲", score: 90 }],
            rowKey: "id",
            ariaLabel: "会话列表",
        });
        expect(screen.getByRole("region", { name: "会话列表" })).toHaveAttribute("tabindex", "0");

        await view.rerender({
            columns,
            data: [{ id: 1, group: "甲", score: 90 }],
            rowKey: "id",
            ariaLabelledby: "custom-table-heading",
        });
        expect(viewport).toHaveAttribute("aria-labelledby", "custom-table-heading");
        expect(viewport).not.toHaveAttribute("aria-label");
    });

    it("仅在可排序列头输出 aria-sort 并在不可排序列省略", async () => {
        const mixedColumns: AmDataTableColumn<ExampleRow>[] = [
            { key: "group", label: "分组", sortable: true },
            { key: "score", label: "分数" },
        ];
        const view = render(TestDataTable, {
            props: {
                columns: mixedColumns,
                data: [{ id: 1, group: "甲", score: 90 }],
                rowKey: "id",
            },
        });

        const headers = screen.getAllByRole("columnheader");
        expect(headers[0]).toHaveAttribute("aria-sort", "none");
        expect(headers[1]).not.toHaveAttribute("aria-sort");

        await fireEvent.click(screen.getByRole("button", { name: /^分组，未排序/ }));
        expect(headers[0]).toHaveAttribute("aria-sort", "ascending");

        await view.rerender({
            columns: mixedColumns,
            data: [{ id: 1, group: "甲", score: 90 }],
            rowKey: "id",
            sortMode: "none",
        });
        for (const header of screen.getAllByRole("columnheader")) {
            expect(header).not.toHaveAttribute("aria-sort");
        }
    });

    it("可选行支持键盘聚焦与 Enter/Space 选中并忽略子交互控件按键", async () => {
        const onCurrentChange = vi.fn();
        const onRowClick = vi.fn();
        const nestedAction = vi.fn();
        render(TestDataTable, {
            props: {
                columns,
                data: [
                    { id: 1, group: "甲", score: 90 },
                    { id: 2, group: "乙", score: 80 },
                ],
                rowKey: "id",
                highlightCurrentRow: true,
                onCurrentChange,
                onRowClick,
            },
            slots: {
                "cell-score": ({ row }: { row: ExampleRow }) =>
                    h(
                        "button",
                        { type: "button", onClick: () => nestedAction(row.id) },
                        `操作 ${row.id}`,
                    ),
            },
        });

        const dataRows = screen.getAllByRole("row").slice(1);
        expect(dataRows[0]).toHaveAttribute("tabindex", "0");
        expect(dataRows[1]).toHaveAttribute("tabindex", "0");

        await fireEvent.keyDown(dataRows[0]!, { key: "Enter" });
        expect(onRowClick).toHaveBeenCalledWith({ id: 1, group: "甲", score: 90 });
        expect(onCurrentChange).toHaveBeenCalledWith({ id: 1, group: "甲", score: 90 });
        expect(dataRows[0]).toHaveAttribute("aria-current", "true");
        expect(dataRows[1]).not.toHaveAttribute("aria-current");

        const spaceEvent = new KeyboardEvent("keydown", {
            key: " ",
            bubbles: true,
            cancelable: true,
        });
        dataRows[1]!.dispatchEvent(spaceEvent);
        await Promise.resolve();
        expect(spaceEvent.defaultPrevented).toBe(true);
        expect(onCurrentChange).toHaveBeenLastCalledWith({ id: 2, group: "乙", score: 80 });
        expect(dataRows[1]).toHaveAttribute("aria-current", "true");

        onRowClick.mockClear();
        onCurrentChange.mockClear();
        const nestedButton = screen.getByRole("button", { name: "操作 1" });
        const nestedSpace = new KeyboardEvent("keydown", {
            key: " ",
            bubbles: true,
            cancelable: true,
        });
        nestedButton.dispatchEvent(nestedSpace);
        await fireEvent.keyDown(nestedButton, { key: "Enter" });
        expect(nestedSpace.defaultPrevented).toBe(false);
        expect(onRowClick).not.toHaveBeenCalled();
        expect(onCurrentChange).not.toHaveBeenCalled();
    });

    it("不可选行不添加行级 tabindex", () => {
        render(TestDataTable, {
            props: {
                columns,
                data: [{ id: 1, group: "甲", score: 90 }],
                rowKey: "id",
            },
        });

        const dataRow = screen.getAllByRole("row")[1]!;
        expect(dataRow).not.toHaveAttribute("tabindex");
    });

    it("树展开按钮同步 aria-expanded 并满足 24x24px 最小目标尺寸", async () => {
        render(TestDataTable, {
            props: {
                columns,
                data: [
                    {
                        id: 1,
                        group: "父级",
                        score: 2,
                        children: [{ id: 2, group: "子级", score: 1 }],
                    },
                ],
                rowKey: "id",
                childrenKey: "children",
                sortMode: "none",
            },
        });

        const expandButton = screen.getByRole("button", { name: "展开父级" });
        expect(expandButton).toHaveAttribute("aria-expanded", "false");
        await fireEvent.click(expandButton);
        expect(screen.getByRole("button", { name: "收起父级" })).toHaveAttribute(
            "aria-expanded",
            "true",
        );

        const expandRule = tableCss.match(/\.am-data-table__expand\s*\{[^}]*\}/)?.[0] ?? "";
        expect(expandRule).toContain("min-width: 24px");
        expect(expandRule).toContain("min-height: 24px");
        expect(expandRule).toContain("width: 24px");
        expect(expandRule).toContain("height: 24px");
        expect(expandRule).toContain("flex: 0 0 24px");
    });

    it("空状态和加载状态在礼貌型 role=status 实时区域中播报", async () => {
        const view = render(TestDataTable, {
            props: {
                columns,
                data: [],
                rowKey: "id",
                emptyText: "暂无结果",
            },
        });

        const emptyStatus = screen.getByRole("status");
        expect(emptyStatus).toHaveAttribute("aria-live", "polite");
        expect(emptyStatus).toHaveTextContent("暂无结果");

        await view.rerender({
            columns,
            data: [],
            rowKey: "id",
            loading: true,
            loadingText: "正在加载…",
        });
        const emptyLoadingStatus = screen.getByRole("status");
        expect(emptyLoadingStatus).toHaveAttribute("aria-live", "polite");
        expect(emptyLoadingStatus).toHaveTextContent("正在加载…");

        await view.rerender({
            columns,
            data: [{ id: 1, group: "甲", score: 90 }],
            rowKey: "id",
            loading: true,
            loadingText: "刷新中…",
        });
        const overlayStatus = screen.getByRole("status");
        expect(overlayStatus).toHaveAttribute("aria-live", "polite");
        expect(overlayStatus).toHaveTextContent("刷新中…");
    });
});
