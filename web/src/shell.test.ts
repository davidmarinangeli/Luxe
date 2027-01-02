// The iPhone app's side of the page, with a stand-in for the Swift half (WebController.swift).
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { RATE } from './pump';

type Msg = { do: string; on?: boolean };
let sent: Msg[] = [];
let answer: (m: Msg) => unknown = () => null;

beforeEach(() => {
  vi.resetModules();
  sent = []; answer = (m) => (m.do === 'mic' ? 'ok' : true);
  (globalThis as any).webkit = { messageHandlers: { luxe: { postMessage: async (m: Msg) => { sent.push(m); return answer(m); } } } };
  (globalThis as any).window ??= globalThis;
});

const b64 = (x: Int16Array) => btoa(String.fromCharCode(...new Uint8Array(x.buffer)));
const load = async () => {
  const s = await import('./shell');
  s.installShell();
  return { s, phone: (globalThis as any).luxeShell as { mic(b: string, ago: number): void; micLost(): void; micBack(): void } };
};

describe('the iPhone shell', () => {
  it('hands samples over unchanged', async () => {
    const { s } = await load();
    const x = new Int16Array([0, 1, -1, 32767, -32768, 1234]);
    expect([...s.pcm(b64(x))]).toEqual([...x]);
  });

  it('times the pump by the age of the sound, and comes back after a call', async () => {
    const { phone } = await load();
    const { Ear } = await import('./ear');
    const now = vi.spyOn(performance, 'now').mockReturnValue(10_000);
    const heard: [boolean, number][] = [], states: string[] = [];
    const ear = Ear.pump(50, (on, at) => heard.push([on, Math.round(at)]), (st) => states.push(st));
    await ear.start();
    expect(ear.state).toBe('listening');
    // 2 s of a quiet room, then 2 s of pump, in the shell's 100 ms pieces; the first one is 40 ms old when it arrives.
    let seed = 7;
    for (let k = 0; k < 40; k++) {
      const x = new Int16Array(1600).map((_, i) => {
        seed = (seed * 1103515245 + 12345) & 0x7fffffff;
        const t = (k * 1600 + i) / RATE;
        return 300 * (seed / 0x7fffffff - 0.5) + (k >= 20 ? 6000 * Math.sin(2 * Math.PI * 50 * t) : 0);
      });
      phone.mic(b64(x), 40);
    }
    // The first piece began at 10 000 - 40 - 100 ms, so the pump at 11 860.
    expect(heard.length).toBe(1);
    expect(heard[0][0]).toBe(true);
    expect(Math.abs(heard[0][1] - 11_860)).toBeLessThan(250);
    phone.micLost();
    expect(ear.state).toBe('off');
    phone.micBack();
    await vi.waitFor(() => expect(ear.state).toBe('listening'));
    ear.stop();
    expect(sent.filter((m) => m.do === 'mic').map((m) => m.on)).toEqual([true, false, true, false]);
    expect(states.at(-1)).toBe('off');
    now.mockRestore();
  });

  it('says when the microphone was refused, and when the step was left before the answer', async () => {
    await load();
    const { Ear } = await import('./ear');
    answer = () => 'blocked';
    const no = Ear.pump(50, () => {}, () => {});
    await no.start();
    expect(no.state).toBe('blocked');
    answer = () => 'ok';
    const left = Ear.pump(50, () => {}, () => {});
    const starting = left.start();
    left.stop();
    await starting;
    expect(left.state).toBe('off');
    expect(sent.at(-1)).toEqual({ do: 'mic', on: false });
  });

  it('takes no tips and links to the shopping page on the website', async () => {
    await load();
    expect((await import('./screens/support')).supportUrl()).toBe('');
    expect((await import('./gear')).gearUrl('es601')).toMatch(/^https:.*\/Luxe\/gear\.html\?m=es601$/);
  });

  it('keeps the screen on until the last one lets go', async () => {
    await load();
    const a = await (navigator as any).wakeLock.request('screen'), b = await (navigator as any).wakeLock.request('screen');
    await a.release(); await a.release();
    expect(sent.filter((m) => m.do === 'awake').map((m) => m.on)).toEqual([true]);
    await b.release();
    expect(sent.filter((m) => m.do === 'awake').map((m) => m.on)).toEqual([true, false]);
  });
});
