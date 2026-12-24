import type {CategoryRecord} from '@/services/shop/category';
import type {SelectOption} from '@/services/shop/common';

export interface CategoryTreeOption {
    label: string;
    value: number;
    children?: CategoryTreeOption[];
}

/** 分类树（buildTree 产物）转 TreeSelect 选项 */
export function toCategoryTreeOptions(rows: CategoryRecord[]): CategoryTreeOption[] {
    return rows
        .filter((row) => row.categoryId != null)
        .map((row) => ({
            label: row.categoryName,
            value: row.categoryId as number,
            children: row.children?.length ? toCategoryTreeOptions(row.children) : undefined,
        }));
}

/** 分类树展开成带层级路径的下拉选项，如「女装 / 内衬 / 衬衫」 */
export function buildCategoryOptions(rows: CategoryRecord[]): SelectOption<number>[] {
    const options: SelectOption<number>[] = [];
    const walk = (nodes: CategoryRecord[], prefix: string) => {
        nodes.forEach((node) => {
            if (node.categoryId == null) return;
            const label = prefix ? `${prefix} / ${node.categoryName}` : node.categoryName;
            options.push({label, value: node.categoryId});
            if (node.children?.length) walk(node.children, label);
        });
    };
    walk(rows, '');
    return options;
}
