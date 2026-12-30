# Spooky Store: Sorting Magical Shelf of a Witch

## Run
1. In Android Studio choose **Open** and select this folder.
2. Let Gradle sync (it downloads Gradle 8.13, AGP 8.13.2 and Kotlin 2.2.21). Install SDK Platform 36 if asked.
3. Choose a device or emulator and press **Run**.

Unit tests: `./gradlew testDebugUnitTest`

## Play
Put every copy of each item into one group connected up, down, left or right.
Tap an item and then a neighbour, or swipe an item one step.

## Code map (app/src/main/java/com/voxcom/spookystore)
| File | Role |
|---|---|
| MagicalItem.kt | Item kinds, counts, emoji, tint |
| Board.kt | Grid, adjacency, flood-fill win check |
| PuzzleGenerator.kt | Random solved shelf, then 100-200 legal swaps |
| GameManager.kt | State, moves, selection, the one swap validator |
| Gesture.kt | Tap / swipe / rejected classification |
| ScreenLayout.kt | Responsive positions and touch-to-cell mapping |
| GameView.kt | Canvas drawing and touch events |
| MainActivity.kt | Hosts the view and keeps the game across recreation |

## Behaviour notes
- Swapping two identical items does nothing and is not counted as a move.
- A swipe is rejected if it is more than 30 degrees off straight or longer than 1.5 cells.
- **Restart** replays the same shelf; **New Shelf** and **Play Again** make a new one.
- Android 16 large screens: the manifest opts out of forced resizing to stay portrait.
  That opt-out ends when targeting API 37.
