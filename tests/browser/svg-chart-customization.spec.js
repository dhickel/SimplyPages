const {test, expect} = require('playwright/test');

const paletteCharts = ['bar', 'line', 'pie', 'scatter'];

async function paint(page, locator) {
    return locator.evaluate(element => {
        const style = getComputedStyle(element);
        const mark = style.fill !== 'none' ? style.fill : style.stroke;
        return {mark, background: style.backgroundColor};
    });
}

async function assertPalette(page, colors) {
    for (const kind of paletteCharts) {
        const chart = page.locator(`#chart-colors-${kind} .sp-chart`);
        await expect(chart).toHaveCount(1);
        const indices = await chart.locator('svg [data-series-index]').evaluateAll(elements => {
            return [...new Set(elements.map(element => element.getAttribute('data-series-index')))];
        });
        const legendIndices = await chart.locator('.sp-chart-legend [data-series-index]').evaluateAll(elements => {
            return [...new Set(elements.map(element => element.getAttribute('data-series-index')))];
        });
        expect(legendIndices).toEqual(indices);
        for (const index of indices) {
            const mark = await paint(page, chart.locator(`svg [data-series-index="${index}"]`).first());
            const swatch = await paint(page, chart.locator(`.sp-chart-legend [data-series-index="${index}"]`).first());
            const expected = colors[index] ?? colors[Number(index) % 2];
            expect(mark.mark, `${kind} mark ${index}`).toBe(expected);
            expect(swatch.background, `${kind} legend ${index}`).toBe(expected);
        }
    }
}

for (const width of [1440, 390]) {
    test(`chart enhancements render responsively at ${width}px`, async ({page}, testInfo) => {
        await page.setViewportSize({width, height: 1000});
        await page.goto('/demos/features/charts?dataset=baseline');
        for (const id of ['chart-data', 'chart-families', 'chart-colors', 'chart-stacking', 'chart-compact'])
            await expect(page.locator(`#${id}`)).toHaveCount(1);
        await expect(page.locator('#chart-colors-preview .sp-chart')).toHaveCount(4);
        await expect(page.locator('#chart-stacking-preview .sp-chart')).toHaveCount(2);
        await expect(page.locator('#chart-compact-preview .sp-chart')).toHaveCount(2);
        await expect(page.locator('#chart-edge-cases')).toHaveJSProperty('open', false);
        await expect(page.locator('#chart-compact-singleton svg')).toBeHidden();
        const familyColors = ['rgb(36, 92, 72)', 'rgb(15, 118, 110)', 'rgb(181, 116, 43)'];
        const families = page.locator('#chart-families .sp-chart');
        await expect(families).toHaveCount(5);
        for (const chart of await families.all()) {
            const indices = await chart.locator('svg [data-series-index]').evaluateAll(elements =>
                [...new Set(elements.map(element => element.getAttribute('data-series-index')))]);
            for (const index of indices) {
                const expected = familyColors[Number(index) % familyColors.length];
                expect((await paint(page, chart.locator(`svg [data-series-index="${index}"]`).first())).mark).toBe(expected);
                expect((await paint(page, chart.locator(`.sp-chart-legend [data-series-index="${index}"]`).first())).background).toBe(expected);
            }
        }
        await assertPalette(page, {0: 'rgb(36, 92, 72)', 1: 'rgba(181, 116, 43, 0.8)'});
        await page.locator('#chart-colors-preview').evaluate(host => {
            host.style.removeProperty('--sp-chart-color-0');
            host.style.removeProperty('--sp-chart-color-1');
        });
        await assertPalette(page, {0: 'rgb(36, 92, 72)', 1: 'rgba(181, 116, 43, 0.8)'});
        expect(await page.locator('#chart-colors-preview style, #chart-colors-preview script, #chart-colors-preview canvas').count()).toBe(0);
        expect(await page.evaluate(() => [...document.querySelectorAll('svg')]
            .every(svg => svg.namespaceURI === 'http://www.w3.org/2000/svg'))).toBe(true);
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
        const screenshot = testInfo.outputPath(`svg-chart-customization-${width}.png`);
        await page.screenshot({path: screenshot, fullPage: true});
        await testInfo.attach(`svg-chart-customization-${width}`, {path: screenshot, contentType: 'image/png'});
    });
}

test('host CSS variables override marks and legend swatches without leaking to another chart', async ({page}) => {
    await page.goto('/demos/features/charts?dataset=baseline');
    const originalFamilyPaint = await paint(page, page.locator('#chart-families .sp-chart svg [data-series-index="0"]').first());
    await page.addStyleTag({content: `
        #chart-colors-preview {
            --sp-chart-color-0: #112233 !important;
            --sp-chart-color-1: #44556680 !important;
        }
    `});
    const expectedAlphaColor = await page.evaluate(() => {
        const reference = document.createElement('span');
        reference.style.setProperty('color', '#44556680', 'important');
        document.body.append(reference);
        const color = getComputedStyle(reference).color;
        reference.remove();
        return color;
    });
    await expect.poll(async () => (await paint(page, page.locator('#chart-colors-bar .sp-chart svg [data-series-index="0"]').first())).mark)
        .toBe('rgb(17, 34, 51)');
    await expect.poll(async () => (await paint(page, page.locator('#chart-colors-bar .sp-chart svg [data-series-index="1"]').first())).mark)
        .toBe(expectedAlphaColor);
    await assertPalette(page, {0: 'rgb(17, 34, 51)', 1: expectedAlphaColor, 2: 'rgb(36, 92, 72)'});
    expect(await paint(page, page.locator('#chart-families .sp-chart svg [data-series-index="0"]').first())).toEqual(originalFamilyPaint);
});

test('stacked geometry preserves signed values and compact options retain axes and tables', async ({page}, testInfo) => {
    await page.setViewportSize({width: 1440, height: 1000});
    await page.goto('/demos/features/charts?dataset=baseline');
    const expected = [['10.0', '5.0', '-2.0'], ['-6.0', '4.0', '3.0'],
        ['8.0', '-3.0', '5.0'], ['-4.0', '2.0', '-1.0']];
    for (const id of ['chart-stacking-grouped', 'chart-stacking-stacked']) {
        const rows = page.locator(`#${id} table tbody tr`);
        await expect(rows).toHaveCount(4);
        for (let row = 0; row < expected.length; row++)
            expect(await rows.nth(row).locator('td').allTextContents()).toEqual(expected[row]);
    }
    const geometry = await page.locator('#chart-stacking-stacked .sp-chart svg').evaluate(svg => {
        const baseline = svg.querySelector('line.sp-chart-baseline');
        const bars = [...svg.querySelectorAll('rect[data-series-index]')]
            .map(rect => ({y: Number(rect.getAttribute('y')), height: Number(rect.getAttribute('height'))}));
        return {baseline: baseline ? Number(baseline.getAttribute('y1')) : undefined, bars};
    });
    expect(geometry.baseline).toBeDefined();
    expect(geometry.bars.length).toBe(12);
    expect(geometry.bars.some(bar => bar.y + bar.height <= geometry.baseline + 0.01 && bar.y < geometry.baseline)).toBe(true);
    expect(geometry.bars.some(bar => bar.y >= geometry.baseline - 0.01)).toBe(true);

    const dense = page.locator('#chart-compact-dense .sp-chart');
    await expect(dense.locator('table tbody tr')).toHaveCount(128);
    await expect(dense.locator('.sp-chart-legend')).toHaveCount(0);
    await expect(dense.locator('svg circle')).toHaveCount(0);
    await expect(page.locator('#chart-compact-singleton svg circle')).toHaveCount(1);
    expect(await dense.locator('svg line[stroke="#e5e7eb"]').count()).toBe(0);
    expect(await dense.locator('svg line[stroke="#374151"]').count()).toBeGreaterThanOrEqual(2);
    expect(await dense.locator('svg text').count()).toBeGreaterThan(4);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
    const screenshot = testInfo.outputPath('svg-chart-enhancements-geometry.png');
    await page.screenshot({path: screenshot, fullPage: true});
    await testInfo.attach('svg-chart-enhancements-geometry', {path: screenshot, contentType: 'image/png'});
});

test('existing HTMX refresh keeps the customized slot palette synchronized with data', async ({page}) => {
    await page.goto('/demos/features/charts?dataset=baseline');
    const wrapper = page.locator('#chart-refresh');
    await page.evaluate(() => {
        window.chartRefreshEvents = [];
        for (const type of ['htmx:afterSwap', 'htmx:afterSettle']) {
            document.addEventListener(type, event => {
                if (event.detail.target?.id === 'chart-refresh')
                    window.chartRefreshEvents.push({type, url: event.detail.xhr.responseURL});
            });
        }
    });
    const expectedEvents = [];
    for (const dataset of ['comparison', 'baseline', 'comparison']) {
        await wrapper.locator('select').selectOption(dataset);
        const [response] = await Promise.all([
            page.waitForResponse(response => response.url() ===
                `http://127.0.0.1:18080/demos/fragments/charts?dataset=${dataset}`),
            wrapper.getByRole('button', {name: 'Refresh chart'}).click()
        ]);
        expect(response.status()).toBe(200);
        expect(response.request().headers()['hx-request']).toBe('true');
        expectedEvents.push(...['htmx:afterSwap', 'htmx:afterSettle'].map(type => ({type, url: response.url()})));
        await expect.poll(() => page.evaluate(() => window.chartRefreshEvents)).toEqual(expectedEvents);
        await expect(page.locator('#chart-refresh')).toHaveCount(1);
        await expect(page.locator('#chart-refresh table tbody tr').first().locator('td').first())
            .toHaveText(dataset === 'comparison' ? '14.0' : '18.0');
        const mark = await paint(page, page.locator('#chart-refresh .sp-chart svg [data-series-index="0"]').first());
        const swatch = await paint(page, page.locator('#chart-refresh .sp-chart .sp-chart-legend [data-series-index="0"]').first());
        expect(mark.mark).toBe('rgb(36, 92, 72)');
        expect(swatch.background).toBe(mark.mark);
        await expect(page.locator('#chart-refresh')).toHaveCount(1);
    }
});

test('singleton edge case is collapsed and compact until opened with the keyboard', async ({page}) => {
    await page.setViewportSize({width: 1440, height: 1000});
    await page.goto('/demos/features/charts#chart-compact');
    const disclosure = page.locator('#chart-edge-cases');
    const chart = page.locator('#chart-compact-singleton svg');
    await expect(disclosure).toHaveJSProperty('open', false);
    await expect(chart).toBeHidden();
    await disclosure.locator(':scope > summary').focus();
    await page.keyboard.press('Enter');
    await expect(disclosure).toHaveJSProperty('open', true);
    await expect(chart).toBeVisible();
    const box = await chart.boundingBox();
    expect(box).not.toBeNull();
    const maximumWidth = await page.evaluate(() => parseFloat(getComputedStyle(document.documentElement).fontSize) * 24);
    expect(box.width).toBeLessThanOrEqual(maximumWidth + 1);
    expect(box.height).toBeLessThanOrEqual(maximumWidth * 240 / 320 + 1);
    await expect(chart.locator('circle')).toHaveCount(1);
    await disclosure.locator(':scope > summary').focus();
    await page.keyboard.press('Enter');
    await expect(disclosure).toHaveJSProperty('open', false);
    await expect(chart).toBeHidden();
});

test('chart enhancements remain server-rendered with JavaScript disabled', async ({browser}) => {
    const context = await browser.newContext({javaScriptEnabled: false, viewport: {width: 390, height: 1000}});
    try {
        const page = await context.newPage();
        await page.goto('http://127.0.0.1:18080/demos/features/charts?dataset=baseline');
        await expect(page.locator('#chart-colors-preview .sp-chart')).toHaveCount(4);
        await expect(page.locator('#chart-stacking-stacked svg')).toBeVisible();
        await expect(page.locator('#chart-compact-dense table tbody tr')).toHaveCount(128);
        await expect(page.locator('#chart-edge-cases')).toHaveJSProperty('open', false);
        await expect(page.locator('#chart-compact-singleton svg')).toBeHidden();
        await page.locator('#chart-edge-cases > summary').click();
        await expect(page.locator('#chart-compact-singleton svg')).toBeVisible();
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
        expect(await page.evaluate(() => [...document.querySelectorAll('svg')]
            .every(svg => svg.namespaceURI === 'http://www.w3.org/2000/svg'))).toBe(true);
    } finally {
        await context.close();
    }
});
