<script setup lang="ts" generic="TData extends object">
import {
    createExpandedRowModel,
    createSortedRowModel,
    rowExpandingFeature,
    rowSortingFeature,
    tableFeatures,
    useTable,
} from "@tanstack/vue-table";
import type { ColumnDef, ExpandedState, SortingState } from "@tanstack/vue-table";
import { computed, getCurrentInstance, ref, watch } from "vue";
import type { CSSProperties } from "vue";

import type { AmDataTableColumn, AmDataTableSortMode } from "./types";
import {
    applyUpdater,
    cloneSorting,
    compareValues,
    isMultiSortEvent,
    lengthValue,
    fixedOffset,
    readPath,
} from "./data-table-utils";

const tableFeatureSet = tableFeatures({
    rowSortingFeature,
    rowExpandingFeature,
    sortedRowModel: createSortedRowModel(),
    expandedRowModel: createExpandedRowModel(),
});

const props = withDefaults(
    defineProps<{
        data: TData[];
        columns: AmDataTableColumn<TData>[];
        rowKey?: (keyof TData & string) | ((row: TData, index: number) => string);
        childrenKey?: keyof TData & string;
        sortMode?: AmDataTableSortMode;
        sorting?: SortingState;
        loading?: boolean;
        emptyText?: string;
        loadingText?: string;
        size?: "large" | "default" | "small";
        bordered?: boolean;
        maxHeight?: number | string;
        defaultExpandAll?: boolean;
        highlightCurrentRow?: boolean;
        currentRowKey?: string | number;
        ariaLabel?: string;
        ariaLabelledby?: string;
    }>(),
    {
        sortMode: "client",
        loading: false,
        emptyText: "暂无数据",
        loadingText: "正在加载…",
        size: "default",
        bordered: false,
        defaultExpandAll: false,
        highlightCurrentRow: false,
    },
);

const emit = defineEmits<{
    sortingChange: [sorting: SortingState];
    rowClick: [row: TData];
    currentChange: [row: TData];
}>();

const instance = getCurrentInstance();
const internalSorting = ref<SortingState>(cloneSorting(props.sorting));
const expanded = ref<ExpandedState>(props.defaultExpandAll ? true : {});
const internalCurrentRowKey = ref<string | number | undefined>(props.currentRowKey);

watch(
    () => props.sorting,
    (sorting) => {
        if (sorting !== undefined) internalSorting.value = cloneSorting(sorting);
    },
    { deep: true },
);
watch(
    () => props.currentRowKey,
    (rowKey) => {
        internalCurrentRowKey.value = rowKey;
    },
);

const columnLookup = computed(
    () => new Map(props.columns.map((column) => [column.key, column] as const)),
);
const tanstackColumns = computed<ColumnDef<typeof tableFeatureSet, TData>[]>(() =>
    props.columns.map((column) => ({
        id: column.key,
        header: column.label,
        accessorFn: (row) =>
            column.accessor
                ? column.accessor(row)
                : readPath(row, column.accessorKey ?? column.key),
        enableSorting: props.sortMode !== "none" && column.sortable === true,
        enableMultiSort: true,
        sortDescFirst: column.sortDescFirst ?? false,
        sortFn: (rowA, rowB, columnId) =>
            compareValues(rowA.getValue(columnId), rowB.getValue(columnId)),
    })),
);

const table = useTable<typeof tableFeatureSet, TData>({
    features: tableFeatureSet,
    get data() {
        return props.data;
    },
    get columns() {
        return tanstackColumns.value;
    },
    initialState: {
        expanded: props.defaultExpandAll ? true : {},
    },
    state: {
        get sorting() {
            return internalSorting.value;
        },
        get expanded() {
            return expanded.value;
        },
    },
    onSortingChange: (updater) => {
        const next = applyUpdater(updater, internalSorting.value);
        internalSorting.value = cloneSorting(next);
        emit("sortingChange", cloneSorting(next));
    },
    onExpandedChange: (updater) => {
        expanded.value = applyUpdater(updater, expanded.value);
    },
    getRowId: (row, index) => resolveRowKey(row, index),
    getSubRows: (row) => readChildren(row),
    enableSorting: props.sortMode !== "none",
    enableMultiSort: true,
    manualSorting: props.sortMode !== "client",
    isMultiSortEvent: (event) => isMultiSortEvent(event),
});

const rows = computed(() => table.getRowModel().rows);
const containerStyle = computed<CSSProperties>(() => ({
    maxHeight: lengthValue(props.maxHeight),
}));
const viewportAriaLabel = computed(() =>
    props.ariaLabelledby ? undefined : props.ariaLabel || "数据表格",
);

function readChildren(row: TData): TData[] | undefined {
    if (!props.childrenKey) return undefined;
    const children = readPath(row, props.childrenKey);
    return Array.isArray(children) ? (children as TData[]) : undefined;
}

function resolveRowKey(row: TData, index: number): string {
    if (typeof props.rowKey === "function") return props.rowKey(row, index);
    if (props.rowKey) {
        const value = readPath(row, props.rowKey);
        if (value !== undefined && value !== null) return String(value);
    }
    return String(index);
}

function columnStyle(columnId: string): CSSProperties {
    const column = columnLookup.value.get(columnId);
    if (!column) return {};
    const style: CSSProperties = {
        width: lengthValue(column.width),
        minWidth: lengthValue(column.minWidth ?? column.width),
        maxWidth: lengthValue(column.maxWidth),
        textAlign: column.align,
    };
    if (column.fixed === "right")
        style.right = `${fixedOffset(props.columns, columnId, "right")}px`;
    if (column.fixed === "left") style.left = `${fixedOffset(props.columns, columnId, "left")}px`;
    return style;
}

function cellClass(columnId: string): Array<string | undefined> {
    const column = columnLookup.value.get(columnId);
    return [
        column?.className,
        column?.ellipsis ? "am-data-table__cell--ellipsis" : undefined,
        column?.fixed ? `am-data-table__cell--fixed-${column.fixed}` : undefined,
    ];
}

function headerClass(columnId: string): Array<string | undefined> {
    const column = columnLookup.value.get(columnId);
    return [
        column?.headerClassName,
        column?.fixed ? `am-data-table__cell--fixed-${column.fixed}` : undefined,
    ];
}

function sortAriaLabel(columnId: string): string {
    const column = table.getColumn(columnId);
    const definition = columnLookup.value.get(columnId);
    if (!column || !definition) return "";
    const current = column.getIsSorted();
    const next = column.getNextSortingOrder();
    const currentText = current === "asc" ? "当前升序" : current === "desc" ? "当前降序" : "未排序";
    const nextText = next === "asc" ? "切换为升序" : next === "desc" ? "切换为降序" : "移除排序";
    return `${definition.label}，${currentText}；${nextText}，按住 Shift、Ctrl 或 Command 可追加多列排序`;
}

function sortTitle(columnId: string): string {
    const column = table.getColumn(columnId);
    const next = column?.getNextSortingOrder();
    const nextText = next === "asc" ? "升序" : next === "desc" ? "降序" : "取消排序";
    return `点击${nextText}；按住 Shift、Ctrl 或 Command 点击可追加多列排序`;
}

const INTERACTIVE_DESCENDANT_SELECTOR =
    "button, a, input, select, textarea, [contenteditable='true'], [role='button'], [role='link']";

function headerAriaSort(columnId: string): "ascending" | "descending" | "none" | undefined {
    const column = table.getColumn(columnId);
    if (!column?.getCanSort()) return undefined;
    const sorted = column.getIsSorted();
    if (sorted === "asc") return "ascending";
    if (sorted === "desc") return "descending";
    return "none";
}

function isRowSelectable(): boolean {
    if (props.highlightCurrentRow) return true;
    const vnodeProps = instance?.vnode.props;
    if (!vnodeProps) return false;
    return Boolean(
        vnodeProps.onRowClick ||
            vnodeProps["onRow-click"] ||
            vnodeProps.onCurrentChange ||
            vnodeProps["onCurrent-change"],
    );
}

function isFromInteractiveDescendant(event: KeyboardEvent): boolean {
    const target = event.target;
    const currentTarget = event.currentTarget;
    if (!(target instanceof Element) || target === currentTarget) return false;
    const interactive = target.closest(INTERACTIVE_DESCENDANT_SELECTOR);
    return interactive !== null && interactive !== currentTarget;
}

function handleRowKeydown(event: KeyboardEvent, row: TData, rowId: string): void {
    if (!isRowSelectable()) return;
    if (event.key !== "Enter" && event.key !== " " && event.key !== "Spacebar") return;
    if (isFromInteractiveDescendant(event)) return;
    if (event.key === " " || event.key === "Spacebar") {
        event.preventDefault();
    }
    selectRow(row, rowId);
}

function selectRow(row: TData, rowId: string): void {
    internalCurrentRowKey.value = rowId;
    emit("rowClick", row);
    emit("currentChange", row);
}

function isCurrentRow(rowId: string): boolean {
    return props.highlightCurrentRow && String(internalCurrentRowKey.value ?? "") === rowId;
}
</script>

<template>
    <div
        class="am-data-table"
        :class="[`am-data-table--${props.size}`, { 'am-data-table--bordered': props.bordered }]"
        :aria-busy="props.loading"
    >
        <div
            class="am-data-table__viewport"
            role="region"
            tabindex="0"
            :aria-label="viewportAriaLabel"
            :aria-labelledby="props.ariaLabelledby"
            :style="containerStyle"
        >
            <table>
                <thead>
                    <tr v-for="headerGroup in table.getHeaderGroups()" :key="headerGroup.id">
                        <th
                            v-for="header in headerGroup.headers"
                            :key="header.id"
                            scope="col"
                            :class="headerClass(header.column.id)"
                            :style="columnStyle(header.column.id)"
                            :aria-sort="headerAriaSort(header.column.id)"
                        >
                            <button
                                v-if="header.column.getCanSort()"
                                class="am-data-table__sort"
                                type="button"
                                :title="sortTitle(header.column.id)"
                                :aria-label="sortAriaLabel(header.column.id)"
                                @click="header.column.getToggleSortingHandler()?.($event)"
                            >
                                <span>{{ columnLookup.get(header.column.id)?.label }}</span>
                                <span
                                    v-if="header.column.getIsSorted()"
                                    class="am-data-table__sort-direction"
                                    aria-hidden="true"
                                    >{{ header.column.getIsSorted() === "asc" ? "↑" : "↓" }}</span
                                >
                                <span
                                    v-if="
                                        header.column.getSortIndex() >= 0 &&
                                        internalSorting.length > 1
                                    "
                                    class="am-data-table__sort-index"
                                    aria-hidden="true"
                                    >{{ header.column.getSortIndex() + 1 }}</span
                                >
                            </button>
                            <span v-else>{{ columnLookup.get(header.column.id)?.label }}</span>
                        </th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-if="rows.length === 0">
                        <td
                            class="am-data-table__empty"
                            :colspan="Math.max(props.columns.length, 1)"
                        >
                            <span role="status" aria-live="polite" aria-atomic="true">
                                {{ props.loading ? props.loadingText : props.emptyText }}
                            </span>
                        </td>
                    </tr>
                    <tr
                        v-for="row in rows"
                        v-else
                        :key="row.id"
                        :tabindex="isRowSelectable() ? 0 : undefined"
                        :aria-current="isCurrentRow(row.id) ? 'true' : undefined"
                        :class="{
                            'am-data-table__row--selectable': isRowSelectable(),
                            'am-data-table__row--current': isCurrentRow(row.id),
                        }"
                        @click="selectRow(row.original, row.id)"
                        @keydown="handleRowKeydown($event, row.original, row.id)"
                    >
                        <td
                            v-for="(cell, cellIndex) in row.getAllCells()"
                            :key="cell.id"
                            :class="cellClass(cell.column.id)"
                            :style="columnStyle(cell.column.id)"
                            :title="
                                columnLookup.get(cell.column.id)?.ellipsis
                                    ? String(cell.getValue() ?? '')
                                    : undefined
                            "
                        >
                            <div
                                v-if="cellIndex === 0 && row.getCanExpand()"
                                class="am-data-table__tree-cell"
                                :style="{ paddingLeft: `${row.depth * 20}px` }"
                            >
                                <button
                                    class="am-data-table__expand"
                                    type="button"
                                    :aria-expanded="row.getIsExpanded()"
                                    :aria-label="`${row.getIsExpanded() ? '收起' : '展开'}${String(cell.getValue() ?? '当前行')}`"
                                    @click.stop="row.toggleExpanded()"
                                >
                                    {{ row.getIsExpanded() ? "−" : "+" }}
                                </button>
                                <slot
                                    :name="`cell-${cell.column.id}`"
                                    :row="row.original"
                                    :value="cell.getValue()"
                                    :index="row.index"
                                    >{{ cell.getValue() ?? "-" }}</slot
                                >
                            </div>
                            <slot
                                v-else
                                :name="`cell-${cell.column.id}`"
                                :row="row.original"
                                :value="cell.getValue()"
                                :index="row.index"
                                >{{ cell.getValue() ?? "-" }}</slot
                            >
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
        <div
            class="am-data-table__live"
            :class="{ 'am-data-table__loading': props.loading && rows.length > 0 }"
            :role="rows.length > 0 ? 'status' : undefined"
            :aria-live="rows.length > 0 ? 'polite' : undefined"
            aria-atomic="true"
        >
            <template v-if="props.loading && rows.length > 0">
                <span class="am-data-table__spinner" aria-hidden="true" />{{ props.loadingText }}
            </template>
        </div>
    </div>
</template>

<style scoped src="./AmDataTable.css"></style>
