const {test, expect} = require('playwright/test');

for (const width of [1440, 390]) {
    test(`SVG chart feature stays responsive at ${width}px`, async ({page}, testInfo) => {
        await page.setViewportSize({width, height: 1000});
        await page.goto('/demos/features/charts?dataset=baseline');
        await expect(page.locator('#chart-refresh')).toHaveCount(1);
        await expect(page.locator('#chart-refresh svg').first()).toBeVisible();
        await page.locator('#chart-refresh details > summary').click();
        await expect(page.locator('#chart-refresh table').first()).toBeVisible();
        await expect(page.locator('#chart-refresh form')).toHaveAttribute('hx-get', '/demos/fragments/charts');
        await expect(page.locator('#chart-refresh form')).toHaveAttribute('hx-swap', 'outerHTML');
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
        expect(await page.evaluate(() => [...document.querySelectorAll('svg')]
            .every(svg => svg.namespaceURI === 'http://www.w3.org/2000/svg'))).toBe(true);
        await expect(page.locator('#chart-edge-cases')).toHaveJSProperty('open', false);
        await expect(page.locator('#chart-compact-singleton svg')).toBeHidden();
        for (const svg of await page.locator('svg:visible').all()) {
            const box = await svg.boundingBox();
            expect(box, 'every SVG should have settled geometry').not.toBeNull();
            expect(box.x).toBeGreaterThanOrEqual(-1);
            expect(box.x + box.width).toBeLessThanOrEqual(width + 1);
        }
        const shot = testInfo.outputPath(`svg-charts-${width}.png`);
        await page.screenshot({path: shot, fullPage: true});
        await testInfo.attach(`svg-charts-${width}`, {path: shot, contentType: 'image/png'});
    });
}

test('chart refresh replaces one stable wrapper and changes only request data', async ({page}) => {
    await page.goto('/demos/features/charts?dataset=baseline');
    const wrapper = page.locator('#chart-refresh');
    await expect(wrapper.locator('select')).toHaveValue('baseline');
    const before = await wrapper.locator('svg').first().evaluate(svg => svg.outerHTML);
    for (const dataset of ['comparison', 'baseline', 'comparison']) {
        const response = page.waitForResponse(r => r.url().includes(`/demos/fragments/charts?dataset=${dataset}`));
        await wrapper.locator('select').selectOption(dataset);
        await wrapper.getByRole('button', {name: 'Refresh chart'}).click();
        expect((await response).status()).toBe(200);
        await expect(page.locator('#chart-refresh')).toHaveCount(1);
        await expect(wrapper.locator('select')).toHaveValue(dataset);
        const firstValue = dataset === 'comparison' ? 14 : 18;
        await expect.poll(async () => Number(await wrapper.locator('table tbody tr').first().locator('td').first().textContent())).toBe(firstValue);
    }
    const after = await wrapper.locator('svg').first().evaluate(svg => svg.outerHTML);
    expect(after).not.toBe(before);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
});

test('chart catalog exposes four component sections and pie/donut previews', async ({page}) => {
    await page.goto('/demos/components/charts');
    for (const id of ['barchart', 'linechart', 'piechart', 'scatterchart'])
        await expect(page.locator(`#${id}`)).toHaveCount(1);
    await expect(page.locator('#barchart svg')).toHaveCount(1);
    await expect(page.locator('#linechart svg')).toHaveCount(1);
    await expect(page.locator('#piechart svg')).toHaveCount(2);
    await expect(page.locator('#scatterchart svg')).toHaveCount(1);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
});

test('chart fragment renders without framework assets and keeps SVG labels inside its viewBox', async ({page, request}) => {
    const response = await request.get('/demos/fragments/charts?dataset=baseline');
    expect(response.ok()).toBe(true);
    await page.setViewportSize({width: 320, height: 800});
    await page.setContent(await response.text());
    await expect(page.locator('svg')).toBeVisible();
    expect(await page.locator('script, link[rel=stylesheet]').count()).toBe(0);
    const bounds = await page.locator('svg').evaluate(svg => {
        const view = svg.viewBox.baseVal;
        return [...svg.querySelectorAll('text')].map(text => {
            const box = text.getBBox();
            const matrix = text.getCTM();
            const inverse = svg.getCTM().inverse();
            const transform = inverse.multiply(matrix);
            const points = [[box.x, box.y], [box.x + box.width, box.y + box.height]]
                .map(([x, y]) => new DOMPoint(x, y).matrixTransform(transform));
            return points.every(p => p.x >= -1 && p.y >= -1 && p.x <= view.width + 1 && p.y <= view.height + 1);
        });
    });
    expect(bounds.every(Boolean)).toBe(true);
    await page.locator('details summary').click();
    await expect(page.locator('table')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
});

test('native GET fallback renders charts without JavaScript', async ({browser}) => {
    const context = await browser.newContext({javaScriptEnabled: false, viewport: {width: 390, height: 1000}});
    try {
        const page = await context.newPage();
        await page.goto('http://127.0.0.1:18080/demos/features/charts?dataset=baseline');
        await page.locator('#chart-refresh select').selectOption('comparison');
        await page.getByRole('button', {name: 'Refresh chart'}).click();
        await expect(page).toHaveURL(/\/demos\/features\/charts\?dataset=comparison/);
        await expect(page.locator('#chart-refresh svg').first()).toBeVisible();
        await page.locator('#chart-refresh details > summary').click();
        await expect(page.locator('#chart-refresh table').first()).toBeVisible();
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
    } finally {
        await context.close();
    }
});
