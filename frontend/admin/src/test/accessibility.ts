import { expect } from "vite-plus/test";

const FORM_CONTROL_SELECTOR = [
    'input:not([type="hidden"]):not([type="file"]):not([type="button"]):not([type="submit"]):not([type="reset"])',
    "textarea",
    "select",
    '[role="combobox"]',
    '[role="spinbutton"]',
    '[role="switch"]',
].join(", ");

/**
 * 计算控件的编程式可访问名称（覆盖 aria-label、aria-labelledby、关联 label 与包裹 label）。
 */
export function getAccessibleName(element: Element): string {
    const ariaLabel = element.getAttribute("aria-label")?.trim();
    if (ariaLabel) return ariaLabel;

    const labelledBy = element.getAttribute("aria-labelledby")?.trim();
    if (labelledBy) {
        const text = labelledBy
            .split(/\s+/)
            .map((id) => element.ownerDocument.getElementById(id)?.textContent?.trim() ?? "")
            .filter(Boolean)
            .join(" ");
        if (text) return text;
    }

    const id = element.getAttribute("id");
    if (id) {
        const escapedId = id.replaceAll('"', '\\"');
        const label = element.ownerDocument.querySelector(`label[for="${escapedId}"]`);
        const labelText = label?.textContent?.trim();
        if (labelText) return labelText;
    }

    const parentLabel = element.closest("label");
    if (parentLabel) {
        const labelText = parentLabel.textContent?.trim();
        if (labelText) return labelText;
    }

    return "";
}

/**
 * 断言容器内所有已渲染的输入控件均具备非空的编程式可访问名称。
 */
export function assertAllFormControlsNamed(root: ParentNode = document.body): void {
    const controls = Array.from(root.querySelectorAll(FORM_CONTROL_SELECTOR)).filter(
        (control) => !control.closest('[aria-hidden="true"]'),
    );
    expect(controls.length).toBeGreaterThan(0);
    const unnamed = controls
        .filter((control) => getAccessibleName(control).length === 0)
        .map((control) => control.outerHTML.slice(0, 140));
    expect(unnamed, `发现未标注可访问名称的控件:\n${unnamed.join("\n")}`).toEqual([]);
}
