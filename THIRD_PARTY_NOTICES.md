# Third-party notices

HFUTPlus is a personal learning project. Its source is independently written; the projects below were consulted for protocol facts or UI/behavior research. No third-party browser script, stylesheet, image, font, or model is bundled in the APK.

## xxt-Tool (MIT)

- Project: <https://github.com/siye4366/xxt-Tool>
- Used for: HTTP endpoint and page-structure facts for Chaoxing course/work lists, details and notices; the shape of the static parser test fixtures.
- No runtime code from xxt-Tool is included in HFUTPlus.

```text
MIT License

Copyright (c) 2026 siye4366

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
```

## mini-hbut (GPL-3.0)

- Project: <https://github.com/superdaobo/mini-hbut>
- License: GNU GPL v3 for that project.
- Used only to confirm protocol facts (learning-platform notice API, teacher-courseware path, login-page detection characteristics) documented in its protocol notes. No source code, test code, assets, or generated data from mini-hbut are copied into HFUTPlus. HFUTPlus remains an independent project.

## HFUTBox / 工小湖

- Reference directory provided by the user: `_ref/HFUTBox_files` (HFUTBox v3.6.2, no LICENSE file in the reference copy).
- HFUTBox's README says its rain-classroom module was migrated from the MIT project 工小湖 (<https://github.com/StalinDev54/gongxiaohu>).
- HFUTPlus uses these references only for protocol facts, security-boundary analysis and UI/behavior inspiration (including v0.24.0 home grouping and grade-sheet statistics fact-checking). No JS, CSS, HTML, images, fonts, models or other resources from HFUTBox/工小湖 are bundled or copied. The rain-classroom automated check-in path is intentionally not implemented; see `docs/27-yuketang-checkin-principle.md`.
- v0.24.0's home and grade sheet are independent Compose/Kotlin implementations; see `docs/30-hfutbox-style-home.md` and `docs/28-grades.md`.

## Cloud-run reference directory (user-provided, no license file)

- Reference directory provided by the user: `D:\黄俊皓`, consulted only to understand the multi-route/automated cloud-run behavior and its risks.
- No script, route task file, map data, cryptographic material, or other asset from that directory is bundled, copied, or imported into HFUTPlus.
- HFUTPlus deliberately does not implement automated running, fake trajectories, route replay execution, or AI-triggered running; see `docs/29-yun-run-multi-route-boundary.md`.
