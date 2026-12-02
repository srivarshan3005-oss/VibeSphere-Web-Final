/**
 * Build a branch tree from flat scenario rows. Pure and testable.
 * A scenario whose parent is missing (deleted, or outside the list) becomes a root,
 * so no scenario is ever dropped from the view.
 */
export type TreeInput = { id: number; name: string; parentId: number | null };
export type TreeNode<T extends TreeInput> = T & { children: TreeNode<T>[]; depth: number };

export function buildScenarioTree<T extends TreeInput>(rows: T[]): TreeNode<T>[] {
  const byId = new Map<number, TreeNode<T>>();
  for (const r of rows) byId.set(r.id, { ...r, children: [], depth: 0 });

  // Break parent cycles first: a node whose ancestor chain loops back to itself becomes a root.
  const inCycle = new Set<number>();
  for (const start of byId.keys()) {
    const chain = new Set<number>();
    let cur: number | null = start;
    while (cur !== null && byId.has(cur) && !chain.has(cur)) {
      chain.add(cur);
      cur = byId.get(cur)!.parentId;
    }
    if (cur !== null && chain.has(cur)) {
      // `cur` is on a loop; detach it so the loop is no longer reachable from above.
      inCycle.add(cur);
    }
  }
  for (const id of inCycle) byId.get(id)!.parentId = null;

  const roots: TreeNode<T>[] = [];
  for (const node of byId.values()) {
    const parent = node.parentId !== null ? byId.get(node.parentId) : undefined;
    if (parent) parent.children.push(node);
    else roots.push(node);
  }

  const seen = new Set<number>();
  const visit = (n: TreeNode<T>, depth: number) => {
    if (seen.has(n.id)) return;
    seen.add(n.id);
    n.depth = depth;
    n.children.sort((a, b) => a.name.localeCompare(b.name));
    for (const c of n.children) visit(c, depth + 1);
  };
  roots.sort((a, b) => a.name.localeCompare(b.name));
  for (const r of roots) visit(r, 0);

  // Safety net: every scenario must appear somewhere, even if a loop slipped through.
  for (const node of byId.values()) {
    if (!seen.has(node.id)) {
      node.parentId = null;
      visit(node, 0);
      roots.push(node);
    }
  }
  return roots;
}

/** Flatten a tree in display order, with depth, for lists and keyboard navigation. */
export function flattenTree<T extends TreeInput>(roots: TreeNode<T>[]): TreeNode<T>[] {
  const out: TreeNode<T>[] = [];
  const walk = (n: TreeNode<T>) => { out.push(n); n.children.forEach(walk); };
  roots.forEach(walk);
  return out;
}
