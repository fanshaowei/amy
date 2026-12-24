import {PieChartOutlined} from '@ant-design/icons';
import {Button, DatePicker, Space, Spin} from 'antd';
import type {Dayjs} from 'dayjs';
import dayjs from 'dayjs';
import {useEffect, useState} from 'react';
import {ShopPage} from '../../../ShopPage';
import {getAccountPanel} from '@/services/shop/finance';
import type {AccountPanelData} from '@/services/shop/finance';
import '../funds.less';

const money = (value?: number | null) => `¥${Number(value ?? 0).toFixed(2)}`;

const EMPTY_DATA: AccountPanelData = {
    voucherAmount: 0,
    toCashAmount: 0,
    balance: 0,
    frozenMoney: 0,
    surplus: 0,
    usePoints: 0,
};

/**
 * 财务 → 会员资金管理 → 资金总览
 * 严格对齐 Tigshop view/finance/accountPanel/List.vue：
 * 日期区间（默认近 7 天）+ 搜索；会员账户信息 4 项 + 余额使用信息 2 项。
 */
export default function AccountPanelPage() {
    const [loading, setLoading] = useState(true);
    const [data, setData] = useState<AccountPanelData>(EMPTY_DATA);
    // 原版 formattedDate(getDays(7, "sub"), "YYYY-MM-DD") ~ 今天
    const [dateRange, setDateRange] = useState<[Dayjs, Dayjs]>([
        dayjs().subtract(7, 'day'),
        dayjs(),
    ]);

    const load = async (range: [Dayjs, Dayjs] = dateRange) => {
        setLoading(true);
        try {
            const result = await getAccountPanel({
                search_start_date: range[0].format('YYYY-MM-DD'),
                search_end_date: range[1].format('YYYY-MM-DD'),
            });
            setData({...EMPTY_DATA, ...(result || {})});
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void load();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const onSearchSubmit = () => {
        void load(dateRange);
    };

    return (
        <ShopPage title="资金总览" icon={<PieChartOutlined/>}>
            <div className="funds-search-warp">
                <Space>
                    <DatePicker.RangePicker
                        value={dateRange}
                        allowClear={false}
                        onChange={(values) => {
                            if (values && values[0] && values[1]) {
                                setDateRange([values[0], values[1]]);
                            }
                        }}
                        style={{width: 260}}
                    />
                    <Button type="primary" onClick={onSearchSubmit}>搜索</Button>
                </Space>
            </div>
            <Spin spinning={loading}>
                <div className="funds-panel-card">
                    <div className="funds-tit-box">
                        <div className="xian"/>
                        <div className="title">会员账户信息</div>
                    </div>
                    <div className="funds-content">
                        <div className="label">
                            <div className="txt">会员充值总额</div>
                            <div className="num">{money(data.voucherAmount)}</div>
                        </div>
                        <div className="label">
                            <div className="txt">提现金额</div>
                            <div className="num">{money(data.toCashAmount)}</div>
                        </div>
                        <div className="label">
                            <div className="txt">会员余额变化金额</div>
                            <div className="num">{money(data.balance)}</div>
                        </div>
                        <div className="label">
                            <div className="txt">会员冻结变化金额</div>
                            <div className="num">{money(data.frozenMoney)}</div>
                        </div>
                    </div>
                    <div className="funds-tit-box">
                        <div className="xian"/>
                        <div className="title">余额使用信息</div>
                    </div>
                    <div className="funds-content">
                        <div className="label">
                            <div className="txt">交易使用余额</div>
                            <div className="num">{money(data.surplus)}</div>
                        </div>
                        <div className="label">
                            <div className="txt">积分使用余额</div>
                            <div className="num">{money(data.usePoints)}</div>
                        </div>
                    </div>
                </div>
            </Spin>
        </ShopPage>
    );
}
