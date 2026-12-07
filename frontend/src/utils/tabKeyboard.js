/**
 * Handles WAI-ARIA horizontal tablist keyboard navigation (ArrowLeft, ArrowRight, Home, End).
 */
export function handleTabListKeyDown(event, tabs, activeTabId, onSelectTab) {
  if (!Array.isArray(tabs) || tabs.length === 0) return;

  const currentIndex = tabs.findIndex((t) => t.id === activeTabId);
  if (currentIndex === -1) return;

  let nextIndex = null;
  if (event.key === 'ArrowRight') {
    nextIndex = (currentIndex + 1) % tabs.length;
  } else if (event.key === 'ArrowLeft') {
    nextIndex = (currentIndex - 1 + tabs.length) % tabs.length;
  } else if (event.key === 'Home') {
    nextIndex = 0;
  } else if (event.key === 'End') {
    nextIndex = tabs.length - 1;
  }

  if (nextIndex !== null) {
    event.preventDefault();
    const nextTab = tabs[nextIndex];
    onSelectTab(nextTab.id);
    const tablist = event.currentTarget.closest('[role="tablist"], nav');
    const buttons = tablist ? tablist.querySelectorAll('[role="tab"], button') : [];
    if (buttons[nextIndex]) {
      buttons[nextIndex].focus();
    }
  }
}
