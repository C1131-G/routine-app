# Android UI measurement audit

Audited 30 November 2026. Evidence: [four-profile emulator run](https://github.com/C1131-G/routine-app/actions/runs/46350389840) and [isolated compact rerun](https://github.com/C1131-G/routine-app/actions/runs/46351170441). The first compact run had an unrelated Pixel Launcher dialog over some screenshots, so the isolated rerun is the visual evidence for that profile. Both runs used the same app code.

## Method and coverage

The manual `Android UI measurements` workflow renders the real Compose screens with seeded local records. It saves a screenshot and clickable semantics report for every state. Each report contains visible bounds and `SemanticsNode.touchBoundsInRoot`, which measures the actual tap area, including Compose's minimum touch-target expansion. The emulator density is 160 dpi.

| Profile | Device size | Font scale | Captures |
| --- | ---: | ---: | ---: |
| Compact phone | 320 × 640 dp | 1.0 | 22 |
| Phone | 390 × 844 dp | 1.0 | 22 |
| Large text phone | 390 × 844 dp | 1.3 | 22 |
| Tablet | 768 × 1024 dp | 1.0 | 22 |

| Screen group | Captured states |
| --- | --- |
| Sign-in and app state | Login, login error, loading, locked, unconfigured |
| Today | Populated, empty, task editor, scrolled editor options, evening review, review footer |
| Habits | List, create dialog, scrolled weekday choices, detail, daily check-in, edit dialog |
| Progress | Streaks, weekly review, weekly review footer |
| Settings | Main screen, delete confirmation |

The app is Android-only, so a desktop browser viewport is not applicable. Native Android date and time picker dialogs use the operating system UI and are outside this custom Compose layout audit. The captures use English labels and the two font scales above.

## Finding ledger

| # | Check | Screens | Initial finding | Fix | Re-measured result |
| --- | --- | --- | --- | --- | --- |
| 1 | Containment, row sizes | Task editor | Repeat choices ran horizontally out of the dialog; chips were 32 dp high. | Wrap choices into rows and make each chip at least 48 dp high. | On the phone, `once` and `weekly` are separate 48 dp rows with an 8 dp vertical gap; the scrolled editor captures `weekly` fully. No horizontal bounds exceed the viewport on any profile. |
| 2 | Containment, row sizes | Progress | The third streak selector was cut off horizontally; chips were 32 dp high. | Wrap selectors with 8 dp horizontal and vertical gaps and 48 dp height. | On the phone, `Daily reviews` starts at (20, 168) and `Avoid sweets` at (20, 224), both 48 dp high. Compact and large-text layouts wrap without horizontal overflow. |
| 3 | Targets, gaps | Habit editor and check-in | Weekday and outcome chips were 32 dp high; stacked weekday rows touched. | Use 48 dp chips and 8 dp row spacing. | The scrolled habit editor shows `Mon`, `Thu`, and `Sun` at y=332, 388, and 444 dp on the phone, each with a 48 dp tap area and an 8 dp gap. The last day is reachable in all four profiles. |
| 4 | Targets, gaps | Today and habit detail | Previous-day, date, and next-day tap areas touched edge to edge. | Add a shared 8 dp row gap. | Phone Today tap areas are x=20–68, 76–314, and 322–370 dp. Tablet Today uses the same 8 dp gaps. Habit check-in uses the same spacing. |
| 5 | Targets, gaps | Habit detail | `Edit habit` and `Archive` tap areas touched. | Add 8 dp between the actions. | Phone tap areas are x=12–99 and 107–181 dp; tablet uses the same 8 dp gap. |
| 6 | Gaps | Settings, daily review, task and habit forms | Some stacked controls had zero or 4 dp between expanded tap areas. | Use 8 dp spacing in the affected columns and review rows. | Settings `Sync now` and `Export all data` are 48 dp high at y=252 and 308 dp on the phone, leaving 8 dp. The task repeat, habit weekday, and streak rows use the same vertical gap. |
| 7 | Axes, containment | All captured states | Content edges and scrolled footers needed cross-screen confirmation. | Align page padding and full-width actions; capture scrolled footers. | Phone primary content spans x=20–370 dp; tablet content spans x=100–748 dp beside its rail. Clickable visible bounds have no horizontal overflow in any of the 88 captures. Both review footer buttons are fully visible when scrolled to. |

## Named exceptions and limits

- Material 3 buttons often draw at 40 dp high. The measured tap bounds are 48 dp high for fully visible enabled buttons, consistent with [Compose's minimum touch-target behavior](https://developer.android.com/develop/ui/compose/accessibility/api-defaults). The audit uses tap bounds for target checks and visible bounds for optical checks.
- A scroll-edge item can have a clipped reported tap rectangle in one screenshot. Examples are `weekly` in the unscrolled task dialog and calendar days at the top of the scrolled weekly footer. The paired scrolled or unscrolled capture shows the same control at its full 48 dp target size. Disabled actions do not have an actionable tap target.
- The system status bar, navigation gesture area, and tablet navigation rail follow Android platform sizing rather than the page's 8 dp content grid.
- Screenshot review found no remaining unexplained axis, text clipping, or icon-centering defect in the captured English states. This is a visual judgment; the JSON files provide the repeatable box and tap measurements.

## Verification

All four emulator profiles completed the instrumentation test and uploaded screenshots and bounds. The [Android checks workflow](https://github.com/C1131-G/routine-app/actions/runs/46350388649) passed for the audited app code. The compact visual evidence comes from the focused rerun because the earlier concurrent emulator run showed a Pixel Launcher system dialog.
