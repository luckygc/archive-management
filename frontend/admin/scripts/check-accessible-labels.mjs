import { readdirSync, readFileSync } from "node:fs";
import { createRequire } from "node:module";
import { dirname, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const scriptDir = dirname(fileURLToPath(import.meta.url));
const adminRoot = resolve(scriptDir, "..");
const srcRoot = resolve(adminRoot, "src");
const require = createRequire(resolve(adminRoot, "package.json"));
const { parse: parseSfc } = require("vue/compiler-sfc");

const TARGET_TAGS = new Set([
    "el-input",
    "el-select",
    "el-date-picker",
    "el-input-number",
    "el-switch",
]);

function vueFiles(dir) {
    return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
        const fullPath = resolve(dir, entry.name);
        if (entry.isDirectory()) return vueFiles(fullPath);
        return entry.isFile() && entry.name.endsWith(".vue") ? [fullPath] : [];
    });
}

function getPropValue(node, propName) {
    for (const prop of node.props ?? []) {
        // 静态属性 (NodeTypes.ATTRIBUTE = 6)
        if (prop.type === 6 && prop.name === propName) {
            return prop.value ? prop.value.content : "";
        }
        // 动态绑定属性 (NodeTypes.DIRECTIVE = 7, name = "bind")
        if (
            prop.type === 7 &&
            prop.name === "bind" &&
            prop.arg?.type === 4 &&
            prop.arg.content === propName
        ) {
            return prop.exp ? prop.exp.content : "";
        }
    }
    return null;
}

function hasProp(node, propName) {
    return getPropValue(node, propName) !== null;
}

function hasNonEmptyProp(node, propName) {
    const value = getPropValue(node, propName);
    return value !== null && value.trim() !== "";
}

function hasAriaLabel(node) {
    return (
        hasNonEmptyProp(node, "aria-label") ||
        hasNonEmptyProp(node, "ariaLabel") ||
        hasNonEmptyProp(node, "aria-labelledby")
    );
}

function isVisibleLabelWrapper(node) {
    if (node.tag === "el-form-item") {
        return hasNonEmptyProp(node, "label");
    }
    if (node.tag === "AmAccessibleField" || node.tag === "am-accessible-field") {
        if (!hasNonEmptyProp(node, "label")) return false;
        const hideLabel = getPropValue(node, "hide-label") ?? getPropValue(node, "hideLabel");
        // 未设置 hide-label 或显式设为 false 时，渲染可见 el-form-item label
        return hideLabel === null || hideLabel.trim() === "false";
    }
    return false;
}

export function checkTemplateAccessibility(source, filePath) {
    const { descriptor } = parseSfc(source);
    if (!descriptor.template?.ast) return [];
    const violations = [];

    function visit(node, ancestors) {
        if (node.type === 1) {
            if (TARGET_TAGS.has(node.tag)) {
                const labeledBySelf = hasAriaLabel(node);
                const labeledByAncestor = ancestors.some((ancestor) =>
                    isVisibleLabelWrapper(ancestor),
                );
                if (!labeledBySelf && !labeledByAncestor) {
                    const displayPath = relative(adminRoot, filePath).replaceAll("\\", "/");
                    violations.push(
                        `${displayPath}:${node.loc.start.line} <${node.tag}> 缺少父级 <el-form-item label> 或 aria-label 属性`,
                    );
                }
            }
            for (const child of node.children ?? []) {
                visit(child, [...ancestors, node]);
            }
            return;
        }
        for (const child of node.children ?? []) {
            visit(child, ancestors);
        }
    }

    visit(descriptor.template.ast, []);
    return violations;
}

export function checkAdminAccessibleLabels(root = srcRoot) {
    return vueFiles(root).flatMap((filePath) =>
        checkTemplateAccessibility(readFileSync(filePath, "utf8"), filePath),
    );
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
    const violations = checkAdminAccessibleLabels();
    if (violations.length > 0) {
        console.error(violations.join("\n"));
        console.error(`静态可访问标签检查失败：发现 ${violations.length} 个未标注标签的输入控件`);
        process.exitCode = 1;
    } else {
        console.log("静态可访问标签检查通过：未发现缺少标签的输入控件");
    }
}
