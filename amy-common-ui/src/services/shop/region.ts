import {fetchData} from './common';

/** 地区树节点（后端 /shop/region/tree 返回，根节点为省级） */
export interface RegionNode {
    regionId: number;
    regionName: string;
    level?: number;
    children?: RegionNode[];
    disabled?: boolean;
}

/** 全国省/市/区地区树 */
export const getRegionTree = () => fetchData<RegionNode[]>('/shop/region/tree');
