import {
  ApartmentOutlined,
  DatabaseOutlined,
  EyeOutlined,
  RightOutlined,
  SettingOutlined,
  ToolOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { PageContainer } from '@ant-design/pro-components';
import { Link, useModel } from '@umijs/max';
import { Card, Col, Row, Space, Tag, Typography } from 'antd';
import type { ReactNode } from 'react';
import styles from './index.less';

const { Title, Paragraph, Text } = Typography;

interface QuickEntry {
  title: string;
  description: string;
  path: string;
  icon: ReactNode;
  color: string;
}

/**
 * 通用底座的快捷入口。
 * 接入新业务时：在此追加业务入口，并在 config/config.ts 的 routes 中注册对应页面。
 */
const QUICK_ENTRIES: QuickEntry[] = [
  { title: '用户管理', description: '账号、角色与权限', path: '/system/user', icon: <UserOutlined />, color: '#4f6ef7' },
  { title: '菜单管理', description: '目录、菜单与按钮权限', path: '/system/menu', icon: <ApartmentOutlined />, color: '#8b5cf6' },
  { title: '参数设置', description: '系统级配置项', path: '/system/config', icon: <SettingOutlined />, color: '#0ea5e9' },
  { title: '定时任务', description: '调度与执行日志', path: '/monitor/job', icon: <EyeOutlined />, color: '#10b981' },
  { title: '代码生成', description: '快速生成 CRUD 骨架', path: '/tool/gen', icon: <ToolOutlined />, color: '#f59e0b' },
  { title: '字典管理', description: '业务枚举统一维护', path: '/system/dict', icon: <DatabaseOutlined />, color: '#ec4899' },
];

export default function WelcomePage() {
  const { initialState } = useModel('@@initialState');
  const displayName = initialState?.currentUser?.nickName || initialState?.currentUser?.userName || '管理员';

  return (
    <PageContainer pageHeaderRender={false} token={{ paddingInlinePageContainerContent: 0 }}>
      <div className={styles.page}>
        <div className={styles.hero}>
          <Text className={styles.heroEyebrow}>AMY ADMIN</Text>
          <Title level={2} className={styles.heroTitle}>欢迎回来，{displayName}</Title>
          <Paragraph className={styles.heroDesc}>
            这里是通用业务管理底座。系统管理、监控与工具开箱即用，业务菜单由后端动态下发。
          </Paragraph>
          <Space size={8} wrap>
            <Tag color="blue">React 18</Tag>
            <Tag color="purple">Ant Design Pro</Tag>
            <Tag color="cyan">Umi Max</Tag>
            <Tag color="green">RuoYi 兼容</Tag>
          </Space>
        </div>

        <div className={styles.sectionHead}>
          <Title level={4} className={styles.sectionTitle}>快捷入口</Title>
          <Text type="secondary">常用系统功能</Text>
        </div>

        <Row gutter={[16, 16]}>
          {QUICK_ENTRIES.map((entry) => (
            <Col key={entry.path} xs={24} sm={12} md={8} lg={8} xl={6}>
              <Link to={entry.path} className={styles.entryLink}>
                <Card hoverable className={styles.entryCard}>
                  <Space size={12} align="start">
                    <span className={styles.entryIcon} style={{ color: entry.color, background: `${entry.color}18` }}>
                      {entry.icon}
                    </span>
                    <span className={styles.entryText}>
                      <Text strong className={styles.entryTitle}>{entry.title}</Text>
                      <Text type="secondary" className={styles.entryDesc}>{entry.description}</Text>
                    </span>
                    <RightOutlined className={styles.entryArrow} />
                  </Space>
                </Card>
              </Link>
            </Col>
          ))}
        </Row>
      </div>
    </PageContainer>
  );
}
