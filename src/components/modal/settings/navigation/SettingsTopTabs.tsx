import React from 'react';
import { X } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Button } from '../kit';
import SettingsSearchField from './SettingsSearchField';
import type { SettingsNavGroup, SettingsSectionId } from './settingsNavModel';
// src/components/modal/settings/navigation/SettingsTopTabs.tsx
// 顶部横排标签导航：最上一行是搜索框 + 关闭，下面是平铺的分类标签带（可横向滚动），
// 分组之间用一根细线隔开，末尾接「帮助」。窄屏（手机）用它替代原来的左抽屉。
// 控件一律走设置 kit 的 Button —— 手写原生控件标签会被 ci/uiPolicy 判红（注释里也别写）。

type SettingsTopTabsProps = {
    groups: SettingsNavGroup[];
    activeId: SettingsSectionId | 'help' | null;
    onSelectSection: (sectionId: SettingsSectionId) => void;
    onSelectHelp: () => void;
    query: string;
    onQueryChange: (query: string) => void;
    onSubmitQuery: () => void;
    onClose: () => void;
    closeLabel: string;
};

export const SettingsTopTabs: React.FC<SettingsTopTabsProps> = ({
    groups,
    activeId,
    onSelectSection,
    onSelectHelp,
    query,
    onQueryChange,
    onSubmitQuery,
    onClose,
    closeLabel,
}) => {
    const { t } = useTranslation();

    return (
        <>
            <div className="relative z-20 flex shrink-0 items-center gap-2 border-b border-[var(--st-line)] bg-[var(--st-side)] px-3 py-2">
                <SettingsSearchField
                    query={query}
                    onQueryChange={onQueryChange}
                    onSubmitQuery={onSubmitQuery}
                    className="min-w-0 flex-1"
                />
                <Button icon={X} tip={closeLabel} onClick={onClose} />
            </div>
            <nav
                aria-label={t('options.settingsNavMenu')}
                data-testid="settings-top-tabs"
                className="relative z-20 flex shrink-0 items-center gap-1 overflow-x-auto border-b border-[var(--st-line)] bg-[var(--st-side)] px-2 py-1.5 [&::-webkit-scrollbar]:hidden"
                style={{ scrollbarWidth: 'none' }}
            >
                {groups.map((group, index) => (
                    <React.Fragment key={group.id}>
                        {index > 0 && (
                            <span className="mx-1 h-4 w-px shrink-0 bg-[var(--st-line)]" aria-hidden="true" />
                        )}
                        {group.items.map(item => (
                            <Button
                                key={item.id}
                                icon={item.icon}
                                onClick={() => onSelectSection(item.id)}
                                variant={activeId === item.id ? 'primary' : 'fill'}
                            >
                                {item.label}
                            </Button>
                        ))}
                    </React.Fragment>
                ))}
                <span className="mx-1 h-4 w-px shrink-0 bg-[var(--st-line)]" aria-hidden="true" />
                <Button
                    onClick={onSelectHelp}
                    variant={activeId === 'help' ? 'primary' : 'fill'}
                >
                    {t('help.title')}
                </Button>
            </nav>
        </>
    );
};

export default SettingsTopTabs;
