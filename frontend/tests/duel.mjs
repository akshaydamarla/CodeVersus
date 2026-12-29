import { chromium } from 'playwright-core'
import assert from 'node:assert/strict'

const origin = 'http://127.0.0.1:5173'
const browser = await chromium.launch({ channel: 'chrome', headless: true })
const host = await browser.newContext({
  permissions: ['clipboard-read', 'clipboard-write'],
})
const guest = await browser.newContext({
  viewport: { width: 390, height: 844 },
})
const a = await host.newPage(),
  b = await guest.newPage()
const button = (page, name) => page.getByRole('button', { name, exact: true })
const stage = (label) => console.log(label)
const solutions = {
  'First Beacon': `
    int n = in.nextInt(), first = 0, peak = Integer.MIN_VALUE;
    for(int i=1;i<=n;i++){
      int value=in.nextInt();
      if(value>peak){peak=value; first=i;}
    }
    System.out.println(first);`,
  'Night Reserve': `
    long balance=0, minimum=0;
    for(int n=in.nextInt();n>0;n--){
      balance+=in.nextLong();
      minimum=Math.min(minimum,balance);
    }
    System.out.println(-minimum);`,
  'Echo Strips': `
    String s=in.next();
    int blocks=1;
    for(int i=1;i<s.length();i++) if(s.charAt(i)!=s.charAt(i-1)) blocks++;
    System.out.println(blocks);`,
  'Pair With Target Sum': `
    int n = in.nextInt(); long target = in.nextLong();
    Map<Long,Integer> prev = new HashMap<>();
    for(int i=0;i<n;i++){
      long value = in.nextLong();
      if(prev.containsKey(target-value)){
        System.out.println(prev.get(target-value)+" "+i);
        return;
      }
      prev.put(value,i);
    }`,
}
try {
  await a.goto(origin)
  await button(a, 'Create invite link').waitFor()
  await a.evaluate(() => document.fonts.ready)
  if (process.env.CV_PREVIEW)
    await a.screenshot({ path: process.env.CV_PREVIEW + '/home.png' })
  await button(a, 'Create invite link').click()
  await button(a, 'Copy invite link').click()
  await button(a, 'Link copied').waitFor()
  const invite = await a.evaluate(() => navigator.clipboard.readText())
  assert.ok(invite.startsWith(origin + '/#invite='))
  const outsider = await browser.newContext()
  const room = new URL(a.url()).hash.slice(6)
  const headers = { 'X-CodeVersus': '1' }
  await outsider.request.post(origin + '/api/v1/duels/guest', { headers })
  assert.equal(
    (await outsider.request.get(origin + '/api/v1/duels/' + room)).status(),
    404,
  )
  assert.equal(
    (
      await outsider.request.post(
        origin + '/api/v1/duels/' + room + '/ticket',
        { headers },
      )
    ).status(),
    404,
  )
  await outsider.close()
  stage('Outsider denied both snapshot and socket ticket')
  await b.goto(invite)
  await button(b, 'Join duel').last().click()
  for (const p of [a, b]) await p.locator('.on').waitFor({ state: 'attached' })
  stage('Two separate guests authenticated over WebSockets')
  await button(a, 'Ready up').click()
  await button(b, 'Ready up').click()
  await Promise.all([a, b].map((p) => p.locator('.cm-content').waitFor()))
  const title = await a.locator('article h2').innerText()
  assert.equal(await b.locator('article h2').innerText(), title)
  const clock = async (p) =>
    (await p.locator('.bar b').innerText())
      .split(':')
      .reduce((m, s) => 60 * m + Number(s), 0)
  const before = await clock(a)
  assert.ok(before <= 480 && before > 460)
  assert.ok(Math.abs(before - (await clock(b))) <= 1)
  stage('Shared problem ' + title + ', ' + before + ' seconds remaining')
  assert.ok(
    await b.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
  )
  if (process.env.CV_PREVIEW)
    await b.screenshot({
      path: process.env.CV_PREVIEW + '/mobile.png',
      fullPage: true,
    })
  if (process.env.CV_PREVIEW)
    await a.screenshot({ path: process.env.CV_PREVIEW + '/arena.png' })
  async function write(page, code) {
    await page.locator('.cm-content').click()
    await page.keyboard.press('ControlOrMeta+a')
    await page.keyboard.insertText(code)
  }
  await write(
    b,
    'class Main { public static void main(String[] args){System.out.println(-1);} }',
  )
  await button(b, 'Submit').click()
  await b.getByText('Wrong answer', { exact: true }).waitFor()
  stage('Rival received WRONG_ANSWER')
  assert.ok(solutions[title])
  await write(
    a,
    'import java.util.*; public class Main { public static void main(String[] args){ Scanner in = new Scanner(System.in);' +
      solutions[title] +
      '}}',
  )
  await a.reload()
  await a
    .locator('.cm-content')
    .getByText(/Scanner/)
    .first()
    .waitFor()
  assert.ok((await clock(a)) < before)
  stage('Refresh restored editor and advancing server clock')
  await button(a, 'Submit').click()
  await a.getByText('You won!', { exact: true }).waitFor()
  await b.getByText('Your rival won', { exact: true }).waitFor()
  await b.reload()
  await b.getByText('Your rival won', { exact: true }).waitFor()
  stage('ACCEPTED, one winner and stable result after refresh')
} catch (error) {
  for (const page of [a, b]) {
    const visible = await page
      .locator('body')
      .innerText()
      .catch(() => '')
    console.log(
      'Visible state',
      visible.replace(/[a-zA-Z0-9_-]{30,}/g, '[redacted]').slice(0, 250),
    )
  }
  console.log(
    'Browser check failed',
    error.name,
    error.message.split('\n')[0].replace(/[a-zA-Z0-9_-]{30,}/g, '[redacted]'),
  )
  process.exitCode = 1
} finally {
  await browser.close()
}
