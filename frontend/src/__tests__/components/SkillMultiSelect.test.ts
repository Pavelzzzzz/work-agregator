import { describe, it, expect } from "vitest";
import { mount } from "@vue/test-utils";
import SkillMultiSelect from "@/components/vacancies/SkillMultiSelect.vue";
import type { SkillFacet } from "@/types/vacancy";

const OPTIONS: SkillFacet[] = [
  { name: "Java", count: 45 },
  { name: "Go", count: 70 },
  { name: "JavaScript", count: 58 },
];

function mountSelect(modelValue: string[] = []) {
  return mount(SkillMultiSelect, {
    props: { options: OPTIONS, modelValue },
  });
}

function last<T>(events: T[][] | undefined): T[] | undefined {
  return events ? events[events.length - 1] : undefined;
}

describe("SkillMultiSelect", () => {
  it("shows 'All skills' label when nothing is selected", () => {
    const wrapper = mountSelect();
    expect(wrapper.find('[data-testid="skill-multiselect-toggle"]').text()).toContain("All skills");
    expect(wrapper.find('[data-testid="skill-multiselect-panel"]').exists()).toBe(false);
  });

  it("toggles the options panel on button click", async () => {
    const wrapper = mountSelect();
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    expect(wrapper.find('[data-testid="skill-multiselect-panel"]').exists()).toBe(true);
    expect(wrapper.text()).toContain("Java");
    expect(wrapper.findAll('input[type="checkbox"]')).toHaveLength(3);
  });

  it("emits update:modelValue with the skill when checked and removes it when unchecked", async () => {
    const wrapper = mountSelect(["Go"]);
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");

    const checkboxes = wrapper.findAll('input[type="checkbox"]');
    await checkboxes[0].setValue(true); // Java
    expect(last(wrapper.emitted("update:modelValue"))).toEqual([["Go", "Java"]]);

    const updated = mountSelect(["Go", "Java"]);
    await updated.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    await updated.findAll('input[type="checkbox"]')[0].setValue(false); // uncheck Java
    expect(last(updated.emitted("update:modelValue"))).toEqual([["Go"]]);
  });

  it("reflects preselected modelValue in the label", () => {
    const wrapper = mountSelect(["Go"]);
    expect(wrapper.find('[data-testid="skill-multiselect-toggle"]').text()).toContain("Go");

    const many = mountSelect(["Go", "Java"]);
    expect(many.find('[data-testid="skill-multiselect-toggle"]').text()).toContain("2 skills");
  });

  it("filters visible options by the filter input", async () => {
    const wrapper = mountSelect();
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    await wrapper.find('[data-testid="skill-filter"]').setValue("ja");
    // "Java" and "JavaScript" match, "Go" does not
    const labels = wrapper.findAll("label");
    expect(labels).toHaveLength(2);
    expect(wrapper.text()).toContain("Java");
    expect(wrapper.text()).toContain("JavaScript");
  });

  it("shows a placeholder when no option matches the filter", async () => {
    const wrapper = mountSelect();
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    await wrapper.find('[data-testid="skill-filter"]').setValue("rust");
    expect(wrapper.text()).toContain("No skills found");
  });

  it("clears the selection via the Clear button", async () => {
    const wrapper = mountSelect(["Go", "Java"]);
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    const clearButton = wrapper.findAll("button").find((b) => b.text() === "Clear");
    expect(clearButton).toBeDefined();
    await clearButton!.trigger("click");
    expect(last(wrapper.emitted("update:modelValue"))).toEqual([[]]);
  });

  it("closes the panel when the backdrop overlay is clicked", async () => {
    const wrapper = mountSelect();
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    expect(wrapper.find('[data-testid="skill-multiselect-panel"]').exists()).toBe(true);
    await wrapper.find(".fixed").trigger("click");
    expect(wrapper.find('[data-testid="skill-multiselect-panel"]').exists()).toBe(false);
  });

  it("renders no full-viewport overlay while the dropdown is closed", () => {
    // Regression: the backdrop used to be rendered unconditionally, so its
    // `fixed inset-0` layer swallowed clicks on every page control above it.
    const wrapper = mountSelect();
    expect(wrapper.findAll(".fixed")).toHaveLength(0);
    expect(wrapper.find('[data-testid="skill-multiselect-backdrop"]').exists()).toBe(false);
  });

  it("renders exactly one backdrop overlay while the dropdown is open", async () => {
    const wrapper = mountSelect();
    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    expect(wrapper.findAll(".fixed")).toHaveLength(1);
    expect(wrapper.find('[data-testid="skill-multiselect-backdrop"]').exists()).toBe(true);

    // Closing via the backdrop removes the overlay from the DOM again.
    await wrapper.find('[data-testid="skill-multiselect-backdrop"]').trigger("click");
    expect(wrapper.findAll(".fixed")).toHaveLength(0);
  });
});
