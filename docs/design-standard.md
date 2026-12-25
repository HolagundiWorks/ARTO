# Design standard

The Android screens of ARTO are Material 3 in the colours of IBM's Carbon. The PC page is Carbon throughout. The same numbers hold in ACAL, ARTO and COBIT. The rules for every app are the [UI and UX guidelines](https://github.com/HolagundiWorks/Esti-Desktop/blob/main/docs/design/ui-ux-guidelines.md).

| Part | Size |
| --- | --- |
| Spacing | 4 dp grid |
| Corners of rectangles | 8 dp; round things are true circles, pills fully rounded |
| Font | Noto Sans everywhere: screens, PDFs, pictures and the PC page. No other font is added. On the PC page, Kannada and Devanagari letters use Noto Sans Kannada and Noto Sans Devanagari where the PC has them |
| Type | Light: 300 for text, 400 for labels, titles and small words, 300 at 18 sp and 200 at 24 sp. Sizes of `Type.java`: 11, 13, 14, 18 and 24 sp |
| Icon | 16 dp |
| Button | 28 dp tall, whatever room it stands in, with 13 sp words. Tabs and switches between a few views are the same |
| Input | 32 dp tall |
| Slider | 2 dp track, 10 dp thumb |
| Switch | 32 × 18 dp |
| Row, and touch target | 36 dp, whatever is drawn |
| Screen edge, between groups | 12 dp |
| Top bar | The logo by itself at the right, 32 dp, and under it the way back, the title and the buttons, 40 dp |

- **Colours** are only in `Tokens.java`, as Carbon's White theme, with Carbon Blue for actions. `res/values/colors.xml` repeats those Android draws with, and `assets/web.html` has the same colours as CSS variables.
- **Weather colours**: temperatures run from blue through green, yellow and orange to the red of an alert, winds from green to red by the Beaufort scale, and sun paths from blue in December to red in June. The figure is always there too.
- **Theme** is light only, in the app, its widgets and on the PC page, whatever the phone or PC is set to. There is no dark theme and no choice of one, as decided on 25 December 2026.
- **PC page**: text 13 px, titles 14, page titles 18, small words 11. Buttons, inputs and table rows 28 px, toolbars and rows of a list 32, header 40, icons 16, square corners. One filled blue button on a page, the others outlined, and red words where something is deleted.
- **Order of a menu**: the work first, then whose it is (company or contractor), then how the app looks and works, then the backup, then Use on PC, and About last with the version and the developer (`Maker.java`). In the menu of a document, what changes it comes first, what is made from it next, and Delete last.
- **Heading of a part**: `Popup.section`, 13 sp in the blue of links, in a row of 36 dp with its plus or pencil at the screen edge, and a rule under it where a list follows. A page begins with one right under the top bar, without space of its own before it.
- **Rows** have 8 dp over and under what is in them, 4 dp where lines of 14 and 13 sp bring their own leading, and a rule after each.
- **Greeting**: Home, the desk display and the PC's Home greet the architect by name (`Profile.greeting`). On the desk it stands at the left, with the company or the motto under it, and the logo keeps the top right corner.
- **Cards and icon buttons** have no background, border or elevation. Dividers and space set things apart, and tables have rules between their rows (`Table.java`).
- **Icons for words**: an action that `Popup.sign` knows an icon for is shown as that icon alone, with its name on a long press and for a screen reader. Others keep their words, as do the answers to a question.
- **Measurements** are typed on one screen: a table of the rows so far, then the description, then Nos, L, B and H, then what is being typed over the keys. Letters take the place of the numbers, at the same height, for the description.
- **Menu**: the main places on a side panel (`SidePanel.java`), opened with the menu button at the right of the top bar. The page has the rest of the screen, down to its foot. The bar on top stays on every page. The logo stands alone at the top right of every page, over the bar.

`tests/DesignTest.java` checks the contrast of every pair of colours, that the colour file matches the tokens, that nothing brings a dark theme or another font, that no colour or type size is written elsewhere, and that the PC page has its compact sizes, reduced motion, forced colours and visible focus.

## Exceptions

| Standard | What is done instead | Reason |
| --- | --- | --- |
| Kotlin and Jetpack Compose | Java with Material Components (Views) | The app is built without Gradle. Moving it would be a rewrite, with no gain for the person using it. |
| Carbon's React components on the web | One page written by hand to Carbon's specifications | It comes from the phone and has to work without the internet. |
| Carbon's IBM Plex Sans | Noto Sans | One font for all the apps, as decided on 25 December 2026. |
| Noto Sans everywhere | The home-screen widgets use the phone's own font | Android does not let a widget bring a font. |
| Carbon icons only | Some icons are drawn in Carbon's style on its 32 unit grid | Carbon's set was not available when they were drawn. Replace them when it is. |
| Material's touch target of 48 dp | 36 dp | The layout is ultra compact, as asked. Small targets are harder to hit for some people. |
| Buttons 28 dp tall | Keys of the calculator and keyboards are taller | They are typed on. |

## Words

A control shows its own state: no 'Off' beside a switch, and no 'None yet' under a heading that has a plus. Words stay where they tell what the control cannot: how near the GPS is, when a backup was made, what went wrong, and how to begin on a page that is empty.

## Not checked

TalkBack with someone who uses it, larger system text sizes, a tablet or foldable, and Windows contrast themes on a real PC.
