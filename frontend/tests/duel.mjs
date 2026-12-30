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
const clock = async (p) =>
  (await p.locator('.bar b').innerText())
    .split(':')
    .reduce((m, s) => 60 * m + Number(s), 0)

async function createInvite() {
  await button(a, 'Create invite link').click()
  await button(a, 'Copy invite link').click()
  await button(a, 'Link copied').waitFor()
  const invite = await a.evaluate(() => navigator.clipboard.readText())
  assert.ok(invite.startsWith(origin + '/#invite='))
  return invite
}

async function joinAndStart(invite, minutes) {
  await b.goto(invite)
  await b.getByText('8–24 min').waitFor()
  await button(b, 'Join duel').last().click()
  for (const p of [a, b]) {
    await p.locator('.on').waitFor({ state: 'attached' })
    await p.getByText(`Duel time · ${minutes} min`).waitFor()
  }
  stage('Two separate guests authenticated over WebSockets')
  await button(a, 'Ready up').click()
  await button(b, 'Ready up').click()
  await Promise.all([a, b].map((p) => p.locator('.cm-content').waitFor()))
  for (const p of [a, b]) {
    const lines = await p.locator('.cm-content .cm-line').allTextContents()
    assert.equal(lines[0], 'import java.util.*;')
    assert.equal(lines[2], 'public class Main {')
  }
  const before = await clock(a)
  assert.ok(before <= minutes * 60 && before > minutes * 60 - 20)
  assert.ok(Math.abs(before - (await clock(b))) <= 1)
  stage(
    minutes + ' minute duel confirmed for both guests with Java starter import',
  )
}

try {
  await a.goto(origin)
  for (const [level, minutes] of [
    ['Medium', 16],
    ['Hard', 24],
  ]) {
    await button(a, level).click()
    assert.equal(
      await a.locator('.facts b').last().innerText(),
      minutes + ' min',
    )
    await joinAndStart(await createInvite(), minutes)
    await button(a, 'Forfeit').click()
    await button(a, 'Forfeit duel').click()
    await a.getByText('Your rival won', { exact: true }).waitFor()
    await b.getByText('You won!', { exact: true }).waitFor()
    await b.goto('about:blank')
    await button(a, 'New duel').click()
  }
  await button(a, 'Create invite link').waitFor()
  await a.evaluate(() => document.fonts.ready)
  assert.equal(await a.locator('.facts b').last().innerText(), '8 min')
  if (process.env.CV_PREVIEW)
    await a.screenshot({ path: process.env.CV_PREVIEW + '/home.png' })
  const invite = await createInvite()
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
  assert.equal(
    (
      await outsider.request.post(origin + '/api/v1/duels/' + room + '/run', {
        headers,
        data: { source: 'class Main {}' },
      })
    ).status(),
    404,
  )
  await outsider.close()
  stage('Outsider denied snapshot, socket ticket and Run')
  await joinAndStart(invite, 8)
  const title = await a.locator('article h2').innerText()
  assert.equal(await b.locator('article h2').innerText(), title)
  const before = await clock(a)
  stage('Shared problem ' + title + ', ' + before + ' seconds remaining')
  assert.ok(
    await b.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
  )
  async function write(page, code) {
    await page.locator('.cm-content').click()
    await page.keyboard.press('ControlOrMeta+a')
    await page.keyboard.insertText(code)
  }
  await write(
    b,
    `class Main {
  public static void main(
      String[] args) {
    System.out.println(-1);
  }
}`,
  )
  assert.ok(await button(b, 'Submit').isEnabled())
  await button(b, 'Run').click()
  await b.getByText('0 / 2 examples passed').waitFor()
  assert.equal(await b.locator('.sample-results tbody tr').count(), 2)
  assert.ok(
    await b
      .locator('.sample-results')
      .innerText()
      .then((text) => text.includes('-1')),
  )
  assert.equal(await a.locator('.sample-results').count(), 0)
  assert.ok(
    await b.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
  )
  if (process.env.CV_PREVIEW) {
    await b.evaluate(() => window.scrollTo(0, 0))
    await b.screenshot({
      path: process.env.CV_PREVIEW + '/mobile.png',
      fullPage: true,
    })
  }
  await write(
    b,
    'class Main { public static void main(String[] args){System.out.println(-2);} }',
  )
  assert.equal(await b.locator('.sample-results').count(), 0)
  stage('Wrong sample output shown only to its author and cleared on edit')
  await button(b, 'Submit').click()
  await b.getByText('Wrong answer', { exact: true }).waitFor()
  stage('Rival received WRONG_ANSWER')
  assert.ok(solutions[title])
  await write(
    a,
    `import java.util.*;

public class Main {
  public static void main(String[] args) {
    Scanner in = new Scanner(System.in);${solutions[title]}
  }
}`,
  )
  await button(a, 'Run').click()
  await a.getByText('2 / 2 examples passed').waitFor()
  assert.ok(await button(a, 'Submit').isEnabled())
  assert.equal(await b.locator('.sample-results').count(), 0)
  await b.getByText('Wrong answer', { exact: true }).waitFor()
  stage('Passing both examples did not end the duel')
  if (process.env.CV_PREVIEW)
    await a.screenshot({ path: process.env.CV_PREVIEW + '/arena.png' })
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
