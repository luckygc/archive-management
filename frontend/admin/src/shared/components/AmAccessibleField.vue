<script setup lang="ts">
import type { FormItemRule } from "element-plus";

withDefaults(
    defineProps<{
        /** 字段可读名称，同时用于可见标签或紧凑模式下的 aria-label */
        label: string;
        /** 紧凑工具栏或行内筛选场景隐藏可见标签，通过插槽 ariaLabel 透传给控件 */
        hideLabel?: boolean;
        prop?: string;
        rules?: FormItemRule | FormItemRule[];
        required?: boolean;
        labelWidth?: string | number;
    }>(),
    { hideLabel: false },
);
</script>

<template>
    <el-form-item
        :label="hideLabel ? undefined : label"
        :prop="prop"
        :rules="rules"
        :required="required"
        :label-width="labelWidth"
    >
        <slot :aria-label="label" />
    </el-form-item>
</template>
