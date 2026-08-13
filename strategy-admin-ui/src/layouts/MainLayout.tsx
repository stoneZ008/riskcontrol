import { Layout, Menu } from 'antd';
import { Outlet, useNavigate, useLocation } from 'react-router-dom';
import {
  ApartmentOutlined,
  HistoryOutlined,
  RocketOutlined,
  ExperimentOutlined,
  ProfileOutlined,
} from '@ant-design/icons';

const { Header, Sider, Content } = Layout;

const menuItems = [
  { key: '/strategies', icon: <ApartmentOutlined />, label: '策略管理' },
  { key: '/rule-sets', icon: <ProfileOutlined />, label: '规则集管理' },
  { key: '/gray', icon: <RocketOutlined />, label: '灰度发布' },
  { key: '/experiments', icon: <ExperimentOutlined />, label: 'A/B 测试' },
];

export default function MainLayout() {
  const navigate = useNavigate();
  const location = useLocation();

  const selectedKey = '/' + location.pathname.split('/')[1];

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider width={220} theme="light" style={{ borderRight: '1px solid #f0f0f0' }}>
        <div style={{ height: 64, display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 700, fontSize: 16, color: '#1677ff' }}>
          风控策略管理平台
        </div>
        <Menu
          mode="inline"
          selectedKeys={[selectedKey]}
          items={menuItems}
          onClick={({ key }) => navigate(key)}
        />
      </Sider>
      <Layout>
        <Header style={{ background: '#fff', padding: '0 24px', display: 'flex', alignItems: 'center', justifyContent: 'space-between', borderBottom: '1px solid #f0f0f0' }}>
          <span style={{ fontSize: 16, fontWeight: 500 }}>RiskControl Strategy Admin</span>
        </Header>
        <Content style={{ padding: 24, overflow: 'auto', background: '#f5f5f5' }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
}
