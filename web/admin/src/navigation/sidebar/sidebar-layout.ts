export type SidebarLocale = "ar" | "en";
export function getSidebarSide(locale: SidebarLocale): "left" | "right" {
  return locale === "ar" ? "right" : "left";
}
export function getSidebarGroups<T extends { items: readonly { id: string }[] }>(
  groups: readonly T[],
  demoAgent: boolean,
): T[] {
  if (!demoAgent) return [...groups];
  return groups
    .map((group) => ({ ...group, items: group.items.filter((item) => item.id === "overview") }))
    .filter((group) => group.items.length > 0) as T[];
}
