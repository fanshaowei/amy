import {useMemo, useState} from 'react';
import {Input, Select} from 'antd';
import type {BrandRecord} from '@/services/shop/brand';
import './BrandSelect.less';

interface BrandSelectProps {
    brands: BrandRecord[];
    firstWords: string[];
    loading?: boolean;
    value?: number[];
    onChange?: (value: number[]) => void;
}

/** 对齐原版 SelectBrand：左侧首字母列表 + 右侧品牌列表，支持搜索与多选 */
export function BrandSelect({brands, firstWords, loading, value, onChange}: BrandSelectProps) {
    const [open, setOpen] = useState(false);
    const [firstWord, setFirstWord] = useState('全部');
    const [keyword, setKeyword] = useState('');
    const selected = value ?? [];

    const options = useMemo(() => {
        const list = brands
            .filter((brand) => brand.brandId != null)
            .map((brand) => ({label: brand.brandName || `#${brand.brandId}`, value: brand.brandId as number}));
        const known = new Set(list.map((item) => item.value));
        for (const id of selected) {
            if (!known.has(id)) list.push({label: `#${id}`, value: id});
        }
        return list;
    }, [brands, selected]);

    const filtered = useMemo(() => {
        const kw = keyword.trim().toLowerCase();
        return options.filter((option) => {
            if (firstWord !== '全部') {
                const brand = brands.find((item) => item.brandId === option.value);
                if (!brand || brand.firstWord !== firstWord) return false;
            }
            return !kw || option.label.toLowerCase().includes(kw);
        });
    }, [options, brands, firstWord, keyword]);

    const toggle = (id: number) => {
        const next = selected.includes(id) ? selected.filter((item) => item !== id) : [...selected, id];
        onChange?.(next);
    };

    return (
        <Select
            mode="multiple"
            allowClear
            loading={loading}
            open={open}
            value={selected}
            options={options}
            placeholder="选择品牌"
            maxTagCount="responsive"
            popupMatchSelectWidth={false}
            styles={{popup: {root: {width: 380, padding: 0}}}}
            onDropdownVisibleChange={(visible) => {
                setOpen(visible);
                if (!visible) {
                    setFirstWord('全部');
                    setKeyword('');
                }
            }}
            onChange={(next) => onChange?.(next as number[])}
            popupRender={() => (
                <div className="brand-select-panel">
                    <div className="brand-select-panel__search">
                        <Input
                            allowClear
                            value={keyword}
                            placeholder="输入品牌名称搜索"
                            onChange={(e) => setKeyword(e.target.value)}
                        />
                    </div>
                    <div className="brand-select-panel__body">
                        <ul className="brand-select-panel__words" onMouseDown={(e) => e.preventDefault()}>
                            {['全部', ...firstWords].map((word) => (
                                <li key={word} className={firstWord === word ? 'is-active' : ''}>
                                    <a onClick={() => setFirstWord(word)}>{word}</a>
                                </li>
                            ))}
                        </ul>
                        <div className="brand-select-panel__list" onMouseDown={(e) => e.preventDefault()}>
                            {filtered.length > 0 ? filtered.map((option) => (
                                <div
                                    key={option.value}
                                    className={`brand-select-panel__item${selected.includes(option.value) ? ' is-selected' : ''}`}
                                    onClick={() => toggle(option.value)}
                                >
                                    {option.label}
                                </div>
                            )) : (
                                <div className="brand-select-panel__empty">暂无品牌</div>
                            )}
                        </div>
                    </div>
                </div>
            )}
        />
    );
}
