import { expect, test } from '@playwright/test';

/**
 * Generates a syntactically valid PDF 1.4 byte buffer with an exact xref table
 * so Apache PDFBox parses magic bytes, page catalog, and text stream cleanly.
 */
function buildValidPdfBuffer(text: string): Buffer {
  const safeText = text.replace(/[()\\]/g, ' ');
  const streamBody = `BT\n/F1 12 Tf\n50 700 Td\n(${safeText}) Tj\nET\n`;

  const objects = [
    '1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n',
    '2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n',
    '3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n',
    `4 0 obj\n<< /Length ${Buffer.byteLength(streamBody, 'ascii')} >>\nstream\n${streamBody}endstream\nendobj\n`,
    '5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n',
  ];

  const header = '%PDF-1.4\n';
  let body = header;
  const offsets: number[] = [];

  for (const obj of objects) {
    offsets.push(Buffer.byteLength(body, 'ascii'));
    body += obj;
  }

  const xrefOffset = Buffer.byteLength(body, 'ascii');
  let xref = `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  for (const offset of offsets) {
    xref += `${String(offset).padStart(10, '0')} 00000 n \n`;
  }
  const trailer = `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`;

  return Buffer.from(body + xref + trailer, 'ascii');
}

const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin.e2e@placementcopilot.local';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'AdminE2ePass123!';

test.describe('PlacementCopilot End-to-End Platform Journey', () => {
  test('full lifecycle across student registration, domains, roadmap, productivity, AI hub, resume, kanban & admin audit logs', async ({
    page,
  }) => {
    const suffix = Date.now();
    const studentEmail = `e2e.student.${suffix}@example.com`;
    const studentPass = 'StudentE2e123!';

    // 1. Register Student & Enter Workspace
    await page.goto('/register');
    await page.getByLabel('Full name').fill('Aanya Verma');
    await page.getByLabel('Email').fill(studentEmail);
    await page.locator('#password').fill(studentPass);
    await page.locator('#confirmPassword').fill(studentPass);
    await page.getByLabel('Target role (optional)').fill('Java Backend Engineer');
    await page.getByRole('button', { name: 'Create account' }).click();

    await expect(page.getByRole('heading', { name: /Welcome, Aanya Verma/i })).toBeVisible();

    const nav = page.getByRole('navigation', { name: 'Primary Navigation' });

    // 2. Onboarding: Enroll in Java Backend Development alongside Common Foundation
    await nav.getByRole('link', { name: 'Career Domains', exact: true }).click();
    await expect(page.getByRole('heading', { name: /Career Domains & Tracks/i })).toBeVisible();
    await expect(page.getByText('Common Foundation').first()).toBeVisible();

    await page.getByLabel('Select Java Backend Development').check();
    await page.getByRole('button', { name: 'Save Selected Domains' }).click();
    await expect(page.getByText(/Roadmap tracks updated/i)).toBeVisible();

    // 3. Roadmap: Check unlocked subtopic -> Readiness > 0%
    await nav.getByRole('link', { name: 'My Roadmaps', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'My Smart Roadmaps' })).toBeVisible();

    const firstEnabledCheckbox = page.locator('input[type="checkbox"]:not(:disabled)').first();
    await expect(firstEnabledCheckbox).toBeVisible();
    await firstEnabledCheckbox.click();
    await expect(firstEnabledCheckbox).toBeChecked();
    await expect(page.getByText(/Overall Deduplicated Curriculum Readiness/i)).toBeVisible();
    await expect(page.locator('text=/[1-9]\\d*\\.\\d%|0\\.[1-9]%/').first()).toBeVisible();

    // 4. Daily Productivity: Complete core goal, add custom goal, log manual session -> Streak updates
    await nav.getByRole('link', { name: 'Productivity & Streaks', exact: true }).click();
    await expect(page.getByRole('heading', { name: /Daily Productivity/i })).toBeVisible();
    await expect(page.getByText(/Core Focus Slots/i)).toBeVisible();

    const coreGoalCheckbox = page.locator('input[type="checkbox"]').first();
    await coreGoalCheckbox.click();
    await expect(coreGoalCheckbox).toBeChecked();

    await page.getByRole('button', { name: 'Log Manual Session' }).click();
    await page.getByLabel('Duration (Minutes)').fill('35');
    await page.locator('#manual-notes').fill('Completed OOP polymorphism exercises');
    await page.getByRole('button', { name: 'Save Session' }).click();
    await expect(page.getByText(/35 min/i).first()).toBeVisible();
    await expect(page.getByText(/1 day streak|Studied Today/i).first()).toBeVisible();

    // 5. AI Hub & Resume Upload (Real PDFBox + PostgreSQL storage)
    await nav.getByRole('link', { name: 'AI Career Coach', exact: true }).click();
    await expect(page.getByRole('heading', { name: /AI Career Coach/i })).toBeVisible();
    await expect(page.getByText(/STUDY ASSISTANT:/i)).toBeVisible();
    await page.getByRole('button', { name: 'New Study Chat' }).click();
    await expect(page.getByText(/Ask anything about your enrolled topics|Study Assistant Session/i).first()).toBeVisible();

    await nav.getByRole('link', { name: 'Resume & JD Match', exact: true }).click();
    await expect(page.getByRole('heading', { name: /Resume Analyzer/i })).toBeVisible();
    const pdfInput = page.locator('input[type="file"]');
    await pdfInput.setInputFiles({
      name: 'aanya_backend_resume.pdf',
      mimeType: 'application/pdf',
      buffer: buildValidPdfBuffer('Aanya Verma Java Spring Boot PostgreSQL REST API Docker Developer'),
    });
    await expect(page.getByText('aanya_backend_resume.pdf', { exact: true })).toBeVisible();
    await expect(page.getByText(/65 chars extracted/i)).toBeVisible();

    // 6. Job Application Kanban & Notification Milestone
    await nav.getByRole('link', { name: 'Job Tracker', exact: true }).click();
    await expect(page.getByRole('heading', { name: /Job Application Kanban/i })).toBeVisible();
    await page.getByRole('button', { name: 'Add Application' }).click();
    await page.getByLabel('Company Name').fill('Atlassian');
    await page.getByLabel('Role Title').fill('SDE-1 Backend');
    await page.getByRole('button', { name: 'Save Application' }).click();
    await expect(page.getByText('Atlassian')).toBeVisible();

    await page.getByLabel('Move Atlassian stage').selectOption('INTERVIEW');
    await expect(page.getByLabel('Move Atlassian stage')).toHaveValue('INTERVIEW');
    await page.getByRole('button', { name: 'Timeline' }).click();
    await expect(page.getByText('Application Event History')).toBeVisible();
    await expect(page.getByText('WISHLIST → INTERVIEW')).toBeVisible();

    // Close drawer before navigating
    await page.locator('[aria-label="Application Detail Timeline"] button').first().click();

    // Verify notification badge updated on milestone stage transition
    await expect(page.getByLabel(/1 unread notifications|unread notifications/i)).toBeVisible();

    // 7. Student RBAC Guard: /admin redirects back to /app
    await page.goto('/admin');
    await expect(page).toHaveURL(/\/app$/);

    // 8. Sign out & Login as Admin -> Analytics, AI Config Mutation & Audit Log Diff Verification
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page).toHaveURL(/\/login/);

    await page.getByLabel('Email').fill(ADMIN_EMAIL);
    await page.getByLabel('Password').fill(ADMIN_PASSWORD);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/\/admin/);
    await expect(page.getByRole('heading', { name: /Admin Overview & Platform Analytics/i })).toBeVisible();
    await expect(page.getByText('AUTHORIZED')).toBeVisible();

    await nav.getByRole('link', { name: 'AI Configs', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'AI Configuration Manager' })).toBeVisible();
    const studyQuota = page.locator('#limit-STUDY_ASSISTANT');
    await studyQuota.fill('65');
    await page.getByRole('button', { name: 'Save STUDY_ASSISTANT' }).click();
    await expect(page.getByText(/Updated AI config for STUDY_ASSISTANT/i)).toBeVisible();

    await nav.getByRole('link', { name: 'Audit Logs', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Admin Audit Logs' })).toBeVisible();
    await expect(page.getByText('UPDATE_AI_CONFIG').first()).toBeVisible();
    await page.getByRole('button', { name: /Before \/ After JSON/i }).first().click();
    await expect(page.getByText('Before State')).toBeVisible();
    await expect(page.getByText('After State')).toBeVisible();
  });
});
