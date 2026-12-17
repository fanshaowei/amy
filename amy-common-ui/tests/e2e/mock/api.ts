import type {Route, Request} from '@playwright/test';

/**
 * 离线 Mock：拦截前端对 /dev-api/** 的全部请求，返回与后端结构一致的固定/可变数据，
 * 使 Playwright E2E 无需真实后端即可验证「定时任务」页面功能。
 * 任务/日志使用进程内内存存储，支持新增/修改/删除后在后续请求中反映。
 */

interface JobRecord {
    jobId?: number;
    jobName?: string;
    jobGroup?: string;
    invokeTarget?: string;
    cronExpression?: string;
    misfirePolicy?: string;
    concurrent?: string;
    status?: string;
    createBy?: string;
    createTime?: string;
    updateBy?: string;
    updateTime?: string;
    remark?: string;
    nextValidTime?: string;
}

interface LogRecord {
    jobLogId?: number;
    jobName?: string;
    jobGroup?: string;
    invokeTarget?: string;
    jobMessage?: string;
    status?: string;
    exceptionInfo?: string;
    startTime?: string;
    endTime?: string;
    createTime?: string;
}

const now = () => new Date().toISOString().slice(0, 19).replace('T', ' ');

let jobs: JobRecord[] = [
    {jobId: 1, jobName: '系统默认（无参）', jobGroup: 'DEFAULT', invokeTarget: 'ryTask.ryNoParams', cronExpression: '0/10 * * * * ?', misfirePolicy: '3', concurrent: '1', status: '1', createBy: 'admin', createTime: now()},
    {jobId: 2, jobName: '系统默认（有参）', jobGroup: 'DEFAULT', invokeTarget: "ryTask.ryParams('ry')", cronExpression: '0/15 * * * * ?', misfirePolicy: '3', concurrent: '1', status: '1', createBy: 'admin', createTime: now()},
    {jobId: 3, jobName: '系统默认（多参）', jobGroup: 'DEFAULT', invokeTarget: "ryTask.ryMultipleParams('ry', true, 2000L, 316.50D, 100)", cronExpression: '0/20 * * * * ?', misfirePolicy: '3', concurrent: '1', status: '1', createBy: 'admin', createTime: now()}
];

let logs: LogRecord[] = [
    {jobLogId: 1, jobName: '系统默认（无参）', jobGroup: 'DEFAULT', invokeTarget: 'ryTask.ryNoParams', jobMessage: '执行成功', status: '0', startTime: '2026-09-06 10:00:00', endTime: '2026-09-06 10:00:01', createTime: '2026-09-06 10:00:01'},
    {jobLogId: 2, jobName: '系统默认（有参）', jobGroup: 'DEFAULT', invokeTarget: "ryTask.ryParams('ry')", jobMessage: '执行失败', status: '1', exceptionInfo: 'mock exception', startTime: '2026-09-06 10:05:00', endTime: '2026-09-06 10:05:02', createTime: '2026-09-06 10:05:02'}
];

function dictData(type: string) {
    const map: Record<string, Array<{dictLabel: string; dictValue: string}>> = {
        sys_job_group: [
            {dictLabel: '默认', dictValue: 'DEFAULT'},
            {dictLabel: '系统', dictValue: 'SYSTEM'}
        ],
        sys_job_status: [
            {dictLabel: '正常', dictValue: '0'},
            {dictLabel: '暂停', dictValue: '1'}
        ],
        sys_common_status: [
            {dictLabel: '正常', dictValue: '0'},
            {dictLabel: '失败', dictValue: '1'}
        ]
    };
    return map[type] || [];
}

export async function mockHandler(route: Route, request: Request) {
    const url = new URL(request.url());
    const path = url.pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const post = request.postData();
    let body: Record<string, unknown> = {};
    if (post) {
        try {
            body = JSON.parse(post);
        } catch {
            body = {};
        }
    }
    const qp = url.searchParams;
    let resp: Record<string, unknown> = {code: 200, msg: '操作成功'};

    if (path === '/auth/login') {
        resp = {code: 200, msg: '操作成功', data: {access_token: 'mock-token', expires_in: 3600}};
    } else if (path === '/code') {
        resp = {code: 200, msg: '操作成功', captchaEnabled: false, uuid: '', img: ''};
    } else if (path === '/system/user/getInfo') {
        resp = {code: 200, msg: '操作成功', user: {userId: 1, userName: 'admin', nickName: '管理员'}, roles: ['admin'], permissions: ['*:*:*']};
    } else if (path === '/system/menu/getRouters') {
        resp = {code: 200, msg: '操作成功', data: []};
    } else if (path.startsWith('/system/dict/data/type/')) {
        const type = path.split('/').pop() as string;
        resp = {code: 200, msg: '操作成功', data: dictData(type)};
    } else if (method === 'GET' && path === '/schedule/job/list') {
        let rows = [...jobs];
        const name = qp.get('jobName');
        if (name) rows = rows.filter((j) => j.jobName?.includes(name));
        const grp = qp.get('jobGroup');
        if (grp) rows = rows.filter((j) => j.jobGroup === grp);
        const st = qp.get('status');
        if (st) rows = rows.filter((j) => j.status === st);
        resp = {code: 200, msg: '操作成功', rows, total: rows.length};
    } else if (method === 'GET' && /^\/schedule\/job\/\d+$/.test(path)) {
        const id = Number(path.split('/').pop());
        resp = {code: 200, msg: '操作成功', data: jobs.find((j) => j.jobId === id) || {}};
    } else if (method === 'POST' && path === '/schedule/job') {
        const id = Math.max(0, ...jobs.map((j) => j.jobId || 0)) + 1;
        const rec: JobRecord = {...(body as JobRecord), jobId: id, createBy: 'admin', createTime: now()};
        jobs.push(rec);
        resp = {code: 200, msg: '操作成功', data: id};
    } else if (method === 'PUT' && path === '/schedule/job') {
        const idx = jobs.findIndex((j) => j.jobId === (body.jobId as number));
        if (idx >= 0) jobs[idx] = {...jobs[idx], ...(body as JobRecord), updateTime: now()};
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'PUT' && path === '/schedule/job/changeStatus') {
        const j = jobs.find((x) => x.jobId === (body.jobId as number));
        if (j) j.status = body.status as string;
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'PUT' && path === '/schedule/job/run') {
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'DELETE' && /^\/schedule\/job\/.+/.test(path)) {
        const ids = (path.split('/').pop() || '').split(',').map(Number);
        jobs = jobs.filter((j) => !ids.includes(j.jobId || 0));
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'GET' && path === '/schedule/job/log/list') {
        let rows = [...logs];
        const name = qp.get('jobName');
        if (name) rows = rows.filter((l) => l.jobName?.includes(name));
        const grp = qp.get('jobGroup');
        if (grp) rows = rows.filter((l) => l.jobGroup === grp);
        const st = qp.get('status');
        if (st) rows = rows.filter((l) => l.status === st);
        resp = {code: 200, msg: '操作成功', rows, total: rows.length};
    } else if (method === 'DELETE' && /^\/schedule\/job\/log\/.+/.test(path)) {
        const ids = (path.split('/').pop() || '').split(',').map(Number);
        logs = logs.filter((l) => !ids.includes(l.jobLogId || 0));
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'DELETE' && path === '/schedule/job/log/clean') {
        logs = [];
        resp = {code: 200, msg: '操作成功'};
    } else if (method === 'POST' && (path === '/schedule/job/export' || path === '/schedule/job/log/export')) {
        return route.fulfill({status: 200, contentType: 'application/octet-stream', body: Buffer.from('mock-export')});
    } else {
        resp = {code: 200, msg: '操作成功', data: null};
    }

    return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify(resp)});
}
