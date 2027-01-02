// How loud the room is, for the bars of the first opening: any sound moves them, a voice as well as the machine.
import { Ear, type EarState, type MicDetector } from './ear';

class Loudness implements MicDetector {
  overFloor = 0;
  private floor = 0;
  feed(buf: Int16Array, n = buf.length) {
    let e = 0;
    for (let i = 0; i < n; i++) e += buf[i] * buf[i];
    const db = 10 * Math.log10(e / Math.max(1, n) + 1);
    // The quietest so far, rising slowly: a fan that starts is soon the room.
    this.floor = this.floor ? Math.min(db, this.floor + .05) : db;
    this.overFloor = Math.max(db - this.floor, this.overFloor * .7);
  }
}
export const roomEar = (onState: (s: EarState) => void) => new Ear(() => new Loudness(), onState, 30);
