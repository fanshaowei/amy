import {defineConfig} from '@playwright/test';

// 离线 Mock 模式：无需真实后端即可运行「定时任务」E2E。
// 通过 AMY_MOCK=1 让 job.spec.ts 在每次测试前挂载 mock 路由。
process.env.AMY_MOCK = '1';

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
        channel: 'chrome',
        trace: 'on-first-retry',
        screenshot: 'only-on-failure'
    },
    projects: [
        {name: 'setup', testMatch: /mock\.setup\.ts/},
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
