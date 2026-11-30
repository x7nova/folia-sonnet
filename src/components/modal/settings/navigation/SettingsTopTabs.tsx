import React from 'react';
import { X } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import SettingsSearchField from './SettingsSearchField';
import type { SettingsNavGroup, SettingsSectionId } from './settingsNavModel';
// src/components/modal/settings/navigation/SettingsTopTabs.tsx
// 顶部横排标签导航：搜索框在最上一行，分类平铺成一条可横向滚动的标签带，
// 分组之间用一根细线隔开，最后跟上「帮助」。窄屏（手机）用它替代左抽屉。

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
    const tabClass = (active: boolean) =>
        `st-t-fast flex shrink-0 items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-[13px] transition-colors ${
            active
                ? 'bg-[var(--st-fill2)] text-[color:var(--st-t1)]'
                : 'text-[color:var(--st-t2)] hover:bg-[var(--st-fill)] hover:text-[color:var(--st-t1)]'
        }`;

    return (
        <>
            <div className="relative z-20 flex shrink-0 items-center gap-2 border-b border-[var(--st-line)] bg-[var(--st-side)] px-3 py-2">
                <SettingsSearchField
                    query={query}
                    onQueryChange={onQueryChange}
                    onSubmitQuery={onSubmitQuery}
                    className="min-w-0 flex-1"
                />
                <button
                    type="button"
                    onClick={onClose}
                    aria-label={closeLabel}
                    title={closeLabel}
                    data-testid="settings-close"
                    className="st-t-fast grid h-8 w-8 shrink-0 place-items-center rounded-lg text-[color:var(--st-t2)] transition-colors hover:bg-[var(--st-fill)] hover:text-[color:var(--st-t1)]"
                >
                    <X size={16} />
                </button>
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
                        {group.items.map(item => {
                            const Icon = item.icon;
                            const active = activeId === item.id;
                            return (
                                <button
                                    key={item.id}
                                    type="button"
                                    onClick={() => onSelectSection(item.id)}
                                    aria-current={active ? 'page' : undefined}
                                    data-testid={`settings-tab-${item.id}`}
                                    className={tabClass(active)}
                                >
                                    <Icon size={14} />
                                    <span className="whitespace-nowrap">{item.label}</span>
                                </button>
                            );
                        })}
                    </React.Fragment>
                ))}
                <span className="mx-1 h-4 w-px shrink-0 bg-[var(--st-line)]" aria-hidden="true" />
                <button
                    type="button"
                    onClick={onSelectHelp}
                    aria-current={activeId === 'help' ? 'page' : undefined}
                    data-testid="settings-tab-help"
                    className={tabClass(activeId === 'help')}
                >
                    <span className="whitespace-nowrap">{t('help.title')}</span>
                </button>
            </nav>
        </>
    );
};

export default SettingsTopTabs;
