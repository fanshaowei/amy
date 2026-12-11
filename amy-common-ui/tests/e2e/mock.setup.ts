import {test as setup, expect} from '@playwright/test';
import {mockHandler} from './mock/api';

const authFile = 'auth/user.json';

/**
 * 离线登录：拦截 /dev-api/** 返回 mock 数据，使用 admin/admin123 登录后保存登录态。
 * 依赖 tests/e2e/playwright.config.mock.ts 设置 AMY_MOCK=1。
 */
setup('authenticate (mock)', async ({page}) => {
    await page.route('**/dev-api/**', mockHandler);
    await page.goto('/');
    await page.getByPlaceholder('请输入账号').fill('admin');
    await page.getByPlaceholder('请输入密码').fill('admin123');
    await page.getByRole('button', {name: /登\s*录/}).click();
    await page.waitForURL('**/welcome', {timeout: 20000});
    await expect(page.getByText('若依管理系统')).toBeTruthy();
    await page.context().storageState({path: authFile});
});
