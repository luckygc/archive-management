import { describe, expect, it } from "vite-plus/test";

import { checkTemplateAccessibility } from "./check-accessible-labels.mjs";

describe("check-accessible-labels", () => {
    it("检测缺少父级 label 且缺少 aria-label 的输入控件", () => {
        const violations = checkTemplateAccessibility(
            `<template>
                <el-form :inline="true">
                    <el-form-item><el-input v-model="keyword" placeholder="关键字" /></el-form-item>
                    <el-select v-model="status" />
                </el-form>
            </template>`,
            "src/pages/demo/DemoPage.vue",
        );
        expect(violations).toHaveLength(2);
    });

    it("放行带可见 label 的 el-form-item、AmAccessibleField 或带 aria-label 的控件", () => {
        const violations = checkTemplateAccessibility(
            `<template>
                <el-form>
                    <el-form-item label="名称"><el-input v-model="name" /></el-form-item>
                    <AmAccessibleField label="角色"><el-select v-model="roleId" /></AmAccessibleField>
                    <AmAccessibleField label="账号" hide-label>
                        <template #default="{ ariaLabel }">
                            <el-input v-model="account" :aria-label="ariaLabel" />
                        </template>
                    </AmAccessibleField>
                    <el-switch v-model="enabled" aria-label="启用规则" />
                </el-form>
            </template>`,
            "src/pages/demo/DemoPage.vue",
        );
        expect(violations).toHaveLength(0);
    });

    it("紧凑模式 AmAccessibleField 若未透传 aria-label 仍会报错", () => {
        const violations = checkTemplateAccessibility(
            `<template>
                <el-form :inline="true">
                    <AmAccessibleField label="账号" hide-label>
                        <el-input v-model="account" />
                    </AmAccessibleField>
                </el-form>
            </template>`,
            "src/pages/demo/DemoPage.vue",
        );
        expect(violations).toHaveLength(1);
    });
});
