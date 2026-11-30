import { readFileSync } from 'node:fs';
import path from 'node:path';
import { describe, expect, it } from 'vitest';

// test/unit/components/settingsCompactNav.test.ts
// 设置弹窗的导航约定：宽屏用左侧栏，窄屏改用顶部横排标签（SettingsTopTabs）。
// 布局本身要浏览器里的媒体查询才看得出来，这里核对几条最容易悄悄回退的结构。

const read = (relativePath: string): string => readFileSync(path.resolve(__dirname, '../../..', relativePath), 'utf8');

const MODAL = 'src/components/modal/SettingsModal.tsx';
const TOP_TABS = 'src/components/modal/settings/navigation/SettingsTopTabs.tsx';

describe('settings navigation in the compact window', () => {
    it('keeps the wide side list on wide screens and swaps in the top tab strip below 768px', () => {
        const modal = read(MODAL);
        expect(modal).toContain("useMediaQuery('(min-width: 768px)')");
        expect(modal).toMatch(/isWideSettingsLayout \? \(\s*<SettingsSideList/);
        expect(modal).toMatch(/\) : \(\s*<SettingsTopTabs/);
    });

    it('lays the categories out as a horizontally scrollable tab strip', () => {
        const tabs = read(TOP_TABS);
        expect(tabs).toContain('overflow-x-auto');
        expect(tabs).toContain('settings-top-tabs');
    });

    it('puts the search field first and the close button after it', () => {
        const tabs = read(TOP_TABS);
        const searchAt = tabs.indexOf('<SettingsSearchField');
        const closeAt = tabs.indexOf('tip={closeLabel}');
        expect(searchAt).toBeGreaterThan(-1);
        expect(closeAt).toBeGreaterThan(searchAt);
    });

    it('moves the close button off the page header in the compact window only', () => {
        expect(read(MODAL)).toContain('showClose={isWideSettingsLayout}');
        expect(read(TOP_TABS)).toMatch(/onClick=\{onClose\}/);
    });

    it('only uses controls from the settings kit', () => {
        const tabs = read(TOP_TABS);
        expect(tabs).toContain('from \'../kit\'');
        expect(tabs).not.toMatch(/<button(?=[\s/>])/);
    });
});
