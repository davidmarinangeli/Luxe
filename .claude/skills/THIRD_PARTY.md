# Where these skills come from

These six folders are copied from [mattpocock/skills](https://github.com/mattpocock/skills), version 1.3.2,
commit `688f28b1fffc493a91d0d92f4a41ec1a8a853194`:

`grill-with-docs`, `grilling`, `domain-modeling`, `prototype`, `improve-codebase-architecture`, `codebase-design`

Changed here:

- `grill-with-docs` and `improve-codebase-architecture`: `disable-model-invocation` removed and a "Use when" added to
  the description. Upstream only a typed slash command starts them, which a session in a project thread never gets.
- The `agents/openai.yaml` files (Codex only) are left out.

Everything else is the original text. How Luxe uses them is in `CLAUDE.md` ("Agent skills"), so an update is: copy the
folders again and redo the first change. `setup-matt-pocock-skills` is not needed: it sets up issue trackers and triage
labels, which none of these six use, and the glossary and decision records work with its default places.

## Licence

MIT License

Copyright (c) 2026 Matt Pocock

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
