import {test as setup, expect} from '@playwright/test';

const authFile = 'auth/user.json';

/**
 * 一次性登录并保存登录态（cookie + token）到 auth/user.json，
 * 后续 e2e 用例通过 storageState 复用，避免每个用例重复登录。
 *
 * 注意：测试环境请关闭登录验证码（captchaEnabled=false），否则无法自动登录。
 */
setup('authenticate', async ({page}) => {
    await page.goto('/');
    await page.getByPlaceholder('请输入账号').fill('admin');
    await page.getByPlaceholder('请输入密码').fill('admin123');

    const codeInput = page.getByPlaceholder('请输入验证码');
    if (await codeInput.isVisible().catch(() => false)) {
        // 测试环境应关闭验证码；若后端返回固定验证码可在此填写。
        throw new Error('检测到验证码输入框，请在测试环境将 captchaEnabled 置为 false 后重试。');
    }

    await page.getByRole('button', {name: /登录|登 录/}).click();
    await page.waitForURL('**/welcome', {timeout: 20000});
    await expect(page.getByText('若依管理系统')).toBeTruthy();
    await page.context().storageState({path: authFile});
});
