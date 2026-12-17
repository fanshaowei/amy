import {expect, test} from '@playwright/test';
import {mockHandler} from './mock/api';

const MOCK = process.env.AMY_MOCK === '1';
const OK_BTN = /确\s*定/;

/**
 * 定时任务（monitor/job）与调度日志（monitor/job-log）模块的端到端功能测试。
 * 依赖 auth.setup.ts 注入的登录态，覆盖：列表渲染、搜索、新增、修改、
 * 状态开关、执行一次、详情抽屉、删除、跳转日志、日志详情。
 */

const UNIQUE_NAME = `E2E_任务_${Date.now()}`;

test.describe('定时任务列表', () => {
    test.beforeEach(async ({page}) => {
        if (MOCK) await page.route('**/dev-api/**', mockHandler);
        await page.goto('/monitor/job');
        await expect(page.getByRole('columnheader', {name: '任务名称'})).toBeVisible();
    });

    test('表头与种子数据渲染', async ({page}) => {
        await expect(page.getByRole('columnheader', {name: '任务组名'})).toBeVisible();
        await expect(page.getByRole('columnheader', {name: 'cron执行表达式'})).toBeVisible();
        await expect(page.getByRole('columnheader', {name: '状态'})).toBeVisible();
        // 至少存在一条种子任务
        await expect(page.locator('table tbody tr').first()).toBeVisible();
    });

    test('按任务名称搜索', async ({page}) => {
        await page.getByLabel('任务名称').fill('系统默认');
        await page.getByRole('button', {name: '搜索'}).click();
        await expect(page.locator('table tbody tr').first()).toContainText('系统默认');
    });

    test('查看任务详情抽屉', async ({page}) => {
        const firstRow = page.locator('table tbody tr').first();
        await firstRow.getByRole('link').first().click();
        await expect(page.getByText('任务详细')).toBeVisible();
        await expect(page.getByText('调用方法')).toBeVisible();
        await page.keyboard.press('Escape');
    });

    test('启用/暂停状态开关', async ({page}) => {
        const sw = page.locator('table tbody tr').first().getByRole('switch');
        const before = await sw.getAttribute('aria-checked');
        await sw.click();
        await page.getByRole('dialog').getByRole('button', {name: OK_BTN}).click();
        await page.waitForTimeout(500);
        const after = await page
            .locator('table tbody tr')
            .first()
            .getByRole('switch')
            .getAttribute('aria-checked');
        expect(after).not.toEqual(before);
    });

    test('执行一次', async ({page}) => {
        const firstRow = page.locator('table tbody tr').first();
        await firstRow.getByRole('button', {name: '更多'}).click();
        await page.getByText('执行一次').click();
        await page.getByRole('dialog').getByRole('button', {name: OK_BTN}).click();
        await expect(page.getByText('执行成功')).toBeVisible();
    });

    test('新增任务', async ({page}) => {
        await page.getByRole('button', {name: '新增'}).click();
        const modal = page.locator('.ant-modal');
        await modal.getByLabel('任务名称').fill(UNIQUE_NAME);
        await modal.getByLabel('任务分组').click();
        await page.getByText('默认', {exact: true}).last().click();
        await modal.getByLabel('调用方法').fill('ryTask.ryNoParams');
        await modal.getByLabel('cron表达式').fill('0 0 2 * * ?');
        await modal.getByRole('button', {name: /确定|确 定/}).click();
        await expect(page.getByText('新增成功')).toBeVisible();
        await expect(page.locator('table tbody')).toContainText(UNIQUE_NAME);
    });

    test('修改任务', async ({page}) => {
        const row = page.locator('tr', {hasText: UNIQUE_NAME});
        await row.getByRole('link', {name: '修改'}).click();
        const modal = page.locator('.ant-modal');
        await modal.getByLabel('cron表达式').fill('0 30 3 * * ?');
        await modal.getByRole('button', {name: /确定|确 定/}).click();
        await expect(page.getByText('修改成功')).toBeVisible();
    });

    test('删除任务', async ({page}) => {
        const row = page.locator('tr', {hasText: UNIQUE_NAME});
        await row.getByRole('checkbox').check();
        await page.getByRole('button', {name: '删除'}).click();
        await page.getByRole('dialog').getByRole('button', {name: /确定/}).click();
        await expect(page.getByText('删除成功')).toBeVisible();
        await expect(page.locator('table tbody')).not.toContainText(UNIQUE_NAME);
    });

    test('跳转调度日志页', async ({page}) => {
        await page.getByRole('button', {name: '日志'}).click();
        await page.waitForURL('**/monitor/job-log');
        await expect(page.getByRole('columnheader', {name: '日志编号'})).toBeVisible();
    });
});

test.describe('调度日志', () => {
    test.beforeEach(async ({page}) => {
        if (MOCK) await page.route('**/dev-api/**', mockHandler);
        await page.goto('/monitor/job-log');
        await expect(page.getByRole('columnheader', {name: '日志编号'})).toBeVisible();
    });

    test('日志列表渲染', async ({page}) => {
        await expect(page.getByRole('columnheader', {name: '任务名称'})).toBeVisible();
        await expect(page.getByRole('columnheader', {name: '执行状态'})).toBeVisible();
    });

    test('查看日志详情抽屉', async ({page}) => {
        const firstRow = page.locator('table tbody tr').first();
        if ((await firstRow.count()) === 0) return; // 暂无日志时跳过
        await firstRow.getByRole('link', {name: '详细'}).click();
        await expect(page.getByText('调度日志详细')).toBeVisible();
        await page.keyboard.press('Escape');
    });
});
