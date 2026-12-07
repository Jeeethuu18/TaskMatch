import { expect } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';

export const VIEWPORTS = [
  { name: 'small-mobile', width: 320, height: 568, category: 'Small mobile' },
  { name: 'standard-mobile', width: 375, height: 812, category: 'Standard mobile' },
  { name: 'large-mobile', width: 430, height: 932, category: 'Large mobile' },
  { name: 'tablet', width: 768, height: 1024, category: 'Tablet' },
  { name: 'small-laptop', width: 1024, height: 768, category: 'Small laptop' },
  { name: 'desktop', width: 1366, height: 768, category: 'Desktop' },
  { name: 'large-desktop', width: 1920, height: 1080, category: 'Large desktop' },
];

export const SCREENSHOT_DIR = path.resolve(
  process.cwd(),
  'test-results',
  'responsive-screenshots'
);

export async function saveResponsiveScreenshot(page, filename) {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
  const targetPath = path.join(SCREENSHOT_DIR, filename);
  await page.screenshot({ path: targetPath, fullPage: false });
  return targetPath;
}

/**
 * Inspects rendered geometry to detect horizontal page overflow, clipped controls,
 * sticky header overlap over headings, and overflowing footers.
 */
export async function assertPageResponsiveIntegrity(page, { label, viewport }) {
  await page.evaluate(() => window.scrollTo(0, 0));

  const report = await page.evaluate(() => {
    const innerWidth = window.innerWidth;
    const docScrollWidth = document.documentElement.scrollWidth;
    const bodyScrollWidth = document.body ? document.body.scrollWidth : innerWidth;

    // Identify elements overflowing past the horizontal viewport edge (ignoring internal scroll containers like overflow-x-auto)
    const overflowingElements = [];
    const headerOverlap = [];
    const header = document.querySelector('header');
    const headerRect = header ? header.getBoundingClientRect() : null;

    const candidates = document.querySelectorAll(
      'header a, header button, main h1, main button, main a, main input, main select, footer, footer p'
    );

    for (const el of candidates) {
      const style = window.getComputedStyle(el);
      if (style.display === 'none' || style.visibility === 'hidden') continue;
      // Skip elements inside horizontally scrollable containers (such as wide data tables)
      if (el.closest('.overflow-x-auto')) continue;

      const rect = el.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) continue;

      if (rect.right > innerWidth + 1 || rect.left < -1) {
        overflowingElements.push({
          tag: el.tagName.toLowerCase(),
          text: (el.textContent || el.getAttribute('aria-label') || '').trim().slice(0, 50),
          left: Math.round(rect.left),
          right: Math.round(rect.right),
          innerWidth,
        });
      }
    }

    if (headerRect && headerRect.height > 0) {
      const mainH1 = document.querySelector('main h1');
      if (mainH1) {
        const h1Rect = mainH1.getBoundingClientRect();
        if (h1Rect.height > 0 && h1Rect.top < headerRect.bottom - 2) {
          headerOverlap.push({
            h1Text: (mainH1.textContent || '').trim().slice(0, 40),
            h1Top: Math.round(h1Rect.top),
            headerBottom: Math.round(headerRect.bottom),
          });
        }
      }
    }

    const footer = document.querySelector('footer');
    const footerRect = footer ? footer.getBoundingClientRect() : null;

    return {
      innerWidth,
      docScrollWidth,
      bodyScrollWidth,
      overflowingElements,
      headerOverlap,
      footerRight: footerRect ? Math.round(footerRect.right) : null,
      headerHeight: headerRect ? Math.round(headerRect.height) : null,
    };
  });

  expect(
    report.docScrollWidth,
    `[${label} @ ${viewport.width}x${viewport.height}] documentElement.scrollWidth (${report.docScrollWidth}) > innerWidth (${report.innerWidth}); overflowing: ${JSON.stringify(report.overflowingElements)}`
  ).toBeLessThanOrEqual(report.innerWidth + 1);

  expect(
    report.overflowingElements,
    `[${label} @ ${viewport.width}x${viewport.height}] clipped/overflowing controls: ${JSON.stringify(report.overflowingElements)}`
  ).toEqual([]);

  expect(
    report.headerOverlap,
    `[${label} @ ${viewport.width}x${viewport.height}] sticky header overlaps heading: ${JSON.stringify(report.headerOverlap)}`
  ).toEqual([]);

  if (report.footerRight !== null) {
    expect(
      report.footerRight,
      `[${label} @ ${viewport.width}x${viewport.height}] footer exceeds viewport width`
    ).toBeLessThanOrEqual(report.innerWidth + 1);
  }
}

/**
 * Verifies modal/dialog width fits the viewport and top/bottom controls are reachable without top clipping.
 */
export async function assertModalFitsViewport(page, dialogLocator, viewport, label) {
  await expect(dialogLocator, `[${label}] modal should be visible`).toBeVisible();

  const metrics = await dialogLocator.evaluate((overlay) => {
    // Modal card is either the dialog element itself or its first inner card child
    const panel =
      overlay.querySelector('.bg-white') ||
      (overlay.firstElementChild ? overlay.firstElementChild : overlay);
    const panelRect = panel.getBoundingClientRect();
    const heading = panel.querySelector('h2, h3');
    const headingRect = heading ? heading.getBoundingClientRect() : panelRect;

    // Test top reachability by resetting overlay scrollTop to 0
    if (overlay.scrollHeight > overlay.clientHeight) {
      overlay.scrollTop = 0;
    }
    const topHeadingAfterReset = heading
      ? heading.getBoundingClientRect().top
      : panel.getBoundingClientRect().top;

    return {
      innerWidth: window.innerWidth,
      innerHeight: window.innerHeight,
      panelLeft: Math.round(panelRect.left),
      panelRight: Math.round(panelRect.right),
      panelWidth: Math.round(panelRect.width),
      topHeadingAfterReset: Math.round(topHeadingAfterReset),
      overlayScrollHeight: overlay.scrollHeight,
      overlayClientHeight: overlay.clientHeight,
    };
  });

  expect(
    metrics.panelLeft,
    `[${label} @ ${viewport.width}x${viewport.height}] modal clipped on left`
  ).toBeGreaterThanOrEqual(-1);
  expect(
    metrics.panelRight,
    `[${label} @ ${viewport.width}x${viewport.height}] modal overflows right edge`
  ).toBeLessThanOrEqual(metrics.innerWidth + 1);
  expect(
    metrics.topHeadingAfterReset,
    `[${label} @ ${viewport.width}x${viewport.height}] modal top heading clipped above viewport (top=${metrics.topHeadingAfterReset})`
  ).toBeGreaterThanOrEqual(0);
}

/**
 * Verifies a data table renders inside a bounded horizontal scroll container without forcing page overflow.
 */
export async function assertTableContained(page, tableLocator, viewport, label) {
  await expect(tableLocator, `[${label}] table should be visible`).toBeVisible();
  const tableCheck = await tableLocator.evaluate((tbl) => {
    const wrapper = tbl.closest('.overflow-x-auto') || tbl.parentElement;
    const wrapperRect = wrapper.getBoundingClientRect();
    const tblRect = tbl.getBoundingClientRect();
    return {
      innerWidth: window.innerWidth,
      docScrollWidth: document.documentElement.scrollWidth,
      wrapperLeft: Math.round(wrapperRect.left),
      wrapperRight: Math.round(wrapperRect.right),
      tableWidth: Math.round(tblRect.width),
      wrapperClientWidth: wrapper.clientWidth,
      wrapperScrollWidth: wrapper.scrollWidth,
    };
  });

  expect(
    tableCheck.wrapperRight,
    `[${label} @ ${viewport.width}x${viewport.height}] table wrapper exceeds viewport`
  ).toBeLessThanOrEqual(tableCheck.innerWidth + 1);
  expect(
    tableCheck.docScrollWidth,
    `[${label} @ ${viewport.width}x${viewport.height}] table caused document horizontal overflow`
  ).toBeLessThanOrEqual(tableCheck.innerWidth + 1);
}
