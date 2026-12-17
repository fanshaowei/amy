import {defineConfig} from '@playwright/test';

/**
 * 定时任务模块的端到端（E2E）自动化测试配置。
 *
 * 运行前准备：
 * 1. 启动后端（amy-gateway / amy-auth / amy-system / amy-job 以及 nacos、redis、mysql），
 *    并确保网关端口 18080 可访问（config.ts 的 dev-api 代理目标）。
 * 2. 测试环境请关闭登录验证码，否则 auth.setup.ts 无法自动登录：
 *    在认证服务配置中将 captchaEnabled 置为 false（如 ruoyi-auth-dev.yml）。
 * 3. 使用默认管理员账号 admin / admin123。
 *
 * 运行：
 *   npx playwright test --config tests/e2e/playwright.config.ts
 * 仅跑某个文件：
 *   npx playwright test tests/e2e/job.spec.ts
 */
export default defineConfig({
    testDir: './',
    timeout: 60_000,
    expect: {timeout: 10_000},
    fullyParallel: false,
    workers: 1,
    reporter: [['list']],
    use: {
        baseURL: 'http://localhost:8000',
        headless: true,
        trace: 'on-first-retry',
        screenshot: 'only-on-failure'
    },
    projects: [
        {name: 'setup', testMatch: /auth\.setup\.ts/},
        {
            name: 'e2e',
            testMatch: /job\.spec\.ts/,
            dependencies: ['setup'],
            use: {storageState: 'auth/user.json'}
        }
    ],
    webServer: {
        command: 'npm run dev',
        url: 'http://localhost:8000',
        reuseExistingServer: true,
        timeout: 180_000
    }
});
