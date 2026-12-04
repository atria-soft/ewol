# Overlays migration report

- roots: test
- options: dry-run=false
- files scanned: 7 (excluded: 0), files changed: 5
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 85; UNDECIDED sites (code left as it is): 10; NOTE sites (to check by hand): 21

## Counts per rule

| rule | count |
|---|---|
| autoDestroy->close | 10 |
| autoDestroy->close(CONFIRMED) | 4 |
| constant.VALIDATE->CONFIRM | 1 |
| defaultButton->setPrimaryButton | 1 |
| dialogSize->minSize.maxSize | 2 |
| dismiss(toast)->toast.close() | 1 |
| handleClose->cancel | 3 |
| handleClose-override->cancel | 2 |
| handleClose-override->cancel (guard) | 2 |
| handleClose-override->cancelAction | 2 |
| handleClose-override->cancelAction (installed) | 2 |
| note.closing-with-listeners | 6 |
| onClose(Runnable)->onClose(result) | 8 |
| popUpWidgetPush->show(window) | 12 |
| popUpWidgetPush->showPopup | 2 |
| rename.activateDefaultButton->pressPrimaryButton | 1 |
| rename.addFooterWidget->addFooter | 6 |
| rename.closePopup->close | 1 |
| rename.dialogSizePercent->sizePercent | 1 |
| rename.dismissAll->closeAll | 1 |
| rename.footer->addFooter | 1 |
| rename.getDefaultButton->getPrimaryButton | 1 |
| rename.getNotification->notifications | 3 |
| rename.getNotificationManager->notifications | 1 |
| rename.isPopUp->isPopup | 1 |
| rename.onValidate->onConfirm | 2 |
| rename.onValidateAll->onConfirmAll | 1 |
| rename.popUpCount->getPopupCount | 1 |
| rename.popUpWidgetPop->closeTopPopup | 3 |
| rename.pushPopup->showPopup | 1 |
| rename.setContentWidget->setContent | 1 |
| rename.setDialogSizePercent->sizePercent | 1 |
| rename.showToast->show | 1 |
| theme-key.MenuPopup.frame->Menu.frame | 1 |
| type.MenuPopup->Menu | 4 |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/t/Defaults.java:23 | `dialog.setDefaultButton(Button.create("OK", () -> dialog.destroy()))` | Dialog.setDefaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t/Defaults.java:32 | `dialog.setDefaultButton(ok)` | Dialog.setDefaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t/Defaults.java:40 | `dialog.defaultButton(Button.create("OK", dialog::destroy))` | Dialog.defaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t/Defaults.java:46 | `dialog.setDefaultButton(Button.create("OK", this::popUpWidgetPop))` | Dialog.setDefaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t/Overlays1.java:51 | `pushPopup(this.pause)` | Window.pushPopup is gone | call showPopup(widget) (or overlay.show(window)) as a statement |
| test/t/Overlays1.java:67 | `FileChooser.CANCEL` | FileChooser.CANCEL is gone | dialog.onCancel(listener), or subscribe(Popup.CLOSE, result -> ...) and test CloseResult.CANCELLED |
| test/t/Overlays1.java:79 | `plain.defaultButton(Button.create("Go"))` | Dialog.defaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t2/Clash.java:3 | `org.atriasoft.ewol.widget.menu.MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |
| test/t2/Clash.java:7 | `MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |
| test/t2/Clash.java:8 | `MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |

## NOTE sites

| site | old code | note | suggestion |
|---|---|---|---|
| test/t/Conflict.java:7 | `class Conflict extends Dialog` | a dialog is as large as its content now (a content with grow() gets 80% of the window, an explicit size is kept) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if the content alone is too small |
| test/t/Conflict.java:17 | `@Override protected void handleClose()` | the override of handleClose() stays as cancel() with the guard `if (!isShowing()) { return; }` of Popup.cancel(): its body uses the name `name`, a parameter of a constructor, which would hide the field | a cancelAction(() -> ...) set in the constructor is the cleaner form: move the body there by hand |
| test/t/Defaults.java:22 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Defaults.java:29 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Defaults.java:39 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Defaults.java:45 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Defaults.java:46 | `this::popUpWidgetPop` | popUpWidgetPop is the action of the default button: closeTopPopup closes CANCELLED | close the dialog itself with close(CloseResult.CONFIRMED) when its onConfirm / onClose listeners must see a confirmation |
| test/t/Defaults.java:46 | `this::popUpWidgetPop` | popUpWidgetPop reference -> closeTopPopup (an overlay on top closes CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Defaults.java:51 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Defaults.java:53 | `dialog.destroy()` | destroy() -> close() (CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Overlays1.java:41 | `popUpWidgetPop()` | popUpWidgetPop() -> closeTopPopup() (an overlay on top closes CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Overlays1.java:56 | `this::popUpWidgetPop` | popUpWidgetPop reference -> closeTopPopup (an overlay on top closes CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Overlays1.java:77 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Overlays1.java:78 | `plain.destroy()` | destroy() -> close() (CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Overlays1.java:82 | `plain.dialogSize(100, 80, 400, 300)` | the old dialog box FILLED its slot up to the largest size; the frame now takes the size of its content within [minSize, maxSize] | look at the dialog: size(w, h) gives the fixed frame the old call made, minWidth(w) a floor, sizePercent(w, h) a share of the window |
| test/t/Overlays1.java:87 | `plain.destroy()` | destroy() -> close() (CANCELLED): this dialog has onClose / onCancel listeners, which run now (the old call ran none) | check each listener is right to run here; a closing that is a 'done' is close(CloseResult.CONFIRMED) |
| test/t/Overlays1.java:93 | `MenuPopup.CLOSE` | MenuPopup.CLOSE carries a CloseResult now (it was Void) | a listener typed Void breaks: prefer onClose(result -> ...) |
| test/t/OwnDialog.java:10 | `class OwnDialog extends Dialog` | a dialog is as large as its content now (a content with grow() gets 80% of the window, an explicit size is kept) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if the content alone is too small |
| test/t/OwnDialog.java:41 | `setDialogSize(200, 100, 300, 200)` | the old dialog box FILLED its slot up to the largest size; the frame now takes the size of its content within [minSize, maxSize] | look at the dialog: size(w, h) gives the fixed frame the old call made, minWidth(w) a floor, sizePercent(w, h) a share of the window |
| test/t/OwnDialog.java:53 | `@Override protected void handleClose()` | the override of handleClose() stays as cancel() with the guard `if (!isShowing()) { return; }` of Popup.cancel(): its superclass OwnDialog has its own handleClose() (a cancelAction would not run past it) | a cancelAction(() -> ...) set in the constructor is the cleaner form: move the body there by hand |
| test/t/Plain.java:6 | `class Plain extends Dialog` | a dialog is as large as its content now (a content with grow() gets 80% of the window, an explicit size is kept) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if the content alone is too small |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
| test/t/Conflict.java:18 | handleClose-override->cancel | `protected void handleClose` | `public void cancel` |
| test/t/Conflict.java:19 | handleClose-override->cancel (guard) | `(first line of the body of handleClose)` | `if (!isShowing()) { return; }` |
| test/t/Conflict.java:21 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/Defaults.java:18 | autoDestroy->close(CONFIRMED) | `destroy()` | `close(CloseResult.CONFIRMED)` |
| test/t/Defaults.java:23 | autoDestroy->close(CONFIRMED) | `destroy()` | `close(CloseResult.CONFIRMED)` |
| test/t/Defaults.java:24 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/Defaults.java:24 | autoDestroy->close | `destroy` | `close` |
| test/t/Defaults.java:25 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Defaults.java:33 | autoDestroy->close | `destroy` | `close` |
| test/t/Defaults.java:34 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/Defaults.java:35 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Defaults.java:40 | autoDestroy->close(CONFIRMED) | `dialog::destroy` | `() -> dialog.close(CloseResult.CONFIRMED)` |
| test/t/Defaults.java:41 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Defaults.java:46 | rename.popUpWidgetPop->closeTopPopup | `popUpWidgetPop` | `closeTopPopup` |
| test/t/Defaults.java:47 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Defaults.java:52 | onClose(Runnable)->onClose(result) | `() ->` | `result ->` |
| test/t/Defaults.java:53 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/Defaults.java:53 | autoDestroy->close | `destroy` | `close` |
| test/t/Defaults.java:54 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Overlays1.java:13 | type.MenuPopup->Menu | `MenuPopup` | `Menu` |
| test/t/Overlays1.java:37 | popUpWidgetPush->show(window) | `popUpWidgetPush(dialog)` | `dialog.show(this)` |
| test/t/Overlays1.java:38 | popUpWidgetPush->show(window) | `this.popUpWidgetPush(Dialog.create().title("Loading").dialogSizePercent(45, 25).cancelAction(() -> {}))` | `Dialog.create().title("Loading").sizePercent(45, 25).cancelAction(() -> {}).show(this)` |
| test/t/Overlays1.java:38 | rename.dialogSizePercent->sizePercent | `dialogSizePercent` | `sizePercent` |
| test/t/Overlays1.java:39 | popUpWidgetPush->showPopup | `popUpWidgetPush` | `showPopup` |
| test/t/Overlays1.java:40 | rename.popUpCount->getPopupCount | `popUpCount` | `getPopupCount` |
| test/t/Overlays1.java:40 | rename.isPopUp->isPopup | `isPopUp` | `isPopup` |
| test/t/Overlays1.java:41 | rename.popUpWidgetPop->closeTopPopup | `popUpWidgetPop` | `closeTopPopup` |
| test/t/Overlays1.java:43 | rename.getNotification->notifications | `getNotification` | `notifications` |
| test/t/Overlays1.java:44 | rename.getNotificationManager->notifications | `getNotificationManager` | `notifications` |
| test/t/Overlays1.java:45 | rename.showToast->show | `showToast` | `show` |
| test/t/Overlays1.java:46 | dismiss(toast)->toast.close() | `manager.dismiss(toast)` | `toast.close()` |
| test/t/Overlays1.java:47 | rename.pushPopup->showPopup | `pushPopup` | `showPopup` |
| test/t/Overlays1.java:56 | rename.popUpWidgetPop->closeTopPopup | `popUpWidgetPop` | `closeTopPopup` |
| test/t/Overlays1.java:57 | autoDestroy->close | `destroy` | `close` |
| test/t/Overlays1.java:58 | rename.dismissAll->closeAll | `dismissAll` | `closeAll` |
| test/t/Overlays1.java:58 | rename.getNotification->notifications | `getNotification` | `notifications` |
| test/t/Overlays1.java:64 | rename.onValidate->onConfirm | `onValidate` | `onConfirm` |
| test/t/Overlays1.java:65 | rename.onValidateAll->onConfirmAll | `onValidateAll` | `onConfirmAll` |
| test/t/Overlays1.java:66 | constant.VALIDATE->CONFIRM | `VALIDATE` | `CONFIRM` |
| test/t/Overlays1.java:68 | onClose(Runnable)->onClose(result) | `this::closed` | `result -> this.closed()` |
| test/t/Overlays1.java:69 | popUpWidgetPush->show(window) | `popUpWidgetPush(chooser)` | `chooser.show(this)` |
| test/t/Overlays1.java:70 | rename.onValidate->onConfirm | `onValidate` | `onConfirm` |
| test/t/Overlays1.java:71 | popUpWidgetPush->show(window) | `popUpWidgetPush(picker)` | `picker.show(this)` |
| test/t/Overlays1.java:78 | rename.footer->addFooter | `footer` | `addFooter` |
| test/t/Overlays1.java:78 | autoDestroy->close | `destroy` | `close` |
| test/t/Overlays1.java:80 | onClose(Runnable)->onClose(result) | `() ->` | `result2 ->` |
| test/t/Overlays1.java:81 | onClose(Runnable)->onClose(result) | `done` | `result2 -> done.run()` |
| test/t/Overlays1.java:82 | onClose(Runnable)->onClose(result) | `this::closed` | `result2 -> this.closed()` |
| test/t/Overlays1.java:82 | dialogSize->minSize.maxSize | `dialogSize(100, 80, 400, 300)` | `minSize(100, 80).maxSize(400, 300)` |
| test/t/Overlays1.java:83 | popUpWidgetPush->show(window) | `popUpWidgetPush(plain)` | `plain.show(this)` |
| test/t/Overlays1.java:84 | rename.getDefaultButton->getPrimaryButton | `getDefaultButton` | `getPrimaryButton` |
| test/t/Overlays1.java:85 | rename.activateDefaultButton->pressPrimaryButton | `activateDefaultButton` | `pressPrimaryButton` |
| test/t/Overlays1.java:87 | autoDestroy->close | `destroy` | `close` |
| test/t/Overlays1.java:91 | type.MenuPopup->Menu | `MenuPopup` | `Menu` |
| test/t/Overlays1.java:91 | type.MenuPopup->Menu | `MenuPopup` | `Menu` |
| test/t/Overlays1.java:92 | onClose(Runnable)->onClose(result) | `() ->` | `result ->` |
| test/t/Overlays1.java:93 | type.MenuPopup->Menu | `MenuPopup` | `Menu` |
| test/t/Overlays1.java:94 | theme-key.MenuPopup.frame->Menu.frame | `"MenuPopup.frame"` | `"Menu.frame"` |
| test/t/Overlays1.java:96 | onClose(Runnable)->onClose(result) | `this::closed` | `result -> this.closed()` |
| test/t/Overlays1.java:98 | rename.closePopup->close | `closePopup` | `close` |
| test/t/Overlays1.java:99 | onClose(Runnable)->onClose(result) | `this::closed` | `result -> this.closed()` |
| test/t/Overlays1.java:100 | popUpWidgetPush->show(window) | `popUpWidgetPush(select)` | `select.show(this)` |
| test/t/Overlays1.java:124 | popUpWidgetPush->show(window) | `windows.popUpWidgetPush(chooser)` | `chooser.show(windows)` |
| test/t/Overlays1.java:125 | popUpWidgetPush->showPopup | `popUpWidgetPush` | `showPopup` |
| test/t/Overlays1.java:126 | rename.getNotification->notifications | `getNotification` | `notifications` |
| test/t/OwnDialog.java:16 | autoDestroy->close(CONFIRMED) | `autoDestroy()` | `close(CloseResult.CONFIRMED)` |
| test/t/OwnDialog.java:21 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/OwnDialog.java:25 | handleClose-override->cancelAction (installed) | `(constructor of OwnDialog)` | `cancelAction(() -> { <the body of handleClose> });` |
| test/t/OwnDialog.java:26 | rename.setContentWidget->setContent | `setContentWidget` | `setContent` |
| test/t/OwnDialog.java:27 | rename.setDialogSizePercent->sizePercent | `setDialogSizePercent` | `sizePercent` |
| test/t/OwnDialog.java:30 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:31 | defaultButton->setPrimaryButton | `setDefaultButton` | `setPrimaryButton` |
| test/t/OwnDialog.java:34 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:35 | handleClose->cancel | `handleClose` | `cancel` |
| test/t/OwnDialog.java:36 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:41 | dialogSize->minSize.maxSize | `setDialogSize(200, 100, 300, 200)` | `minSize(200, 100).maxSize(300, 200)` |
| test/t/OwnDialog.java:42 | handleClose->cancel | `handleClose` | `cancel` |
| test/t/OwnDialog.java:44 | handleClose-override->cancelAction | `@Override protected void handleClose() { this.signalCancel.emit(); autoDestroy(); }` | `` |
| test/t/OwnDialog.java:48 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/OwnDialog.java:54 | handleClose-override->cancel | `protected void handleClose` | `public void cancel` |
| test/t/OwnDialog.java:55 | handleClose-override->cancel (guard) | `(first line of the body of handleClose)` | `if (!isShowing()) { return; }` |
| test/t/OwnDialog.java:55 | handleClose->cancel | `handleClose` | `cancel` |
| test/t/Plain.java:10 | handleClose-override->cancelAction (installed) | `(constructor of Plain)` | `cancelAction(() -> { <the body of handleClose> });` |
| test/t/Plain.java:17 | handleClose-override->cancelAction | `/** Counts the cancel, closes. */ @Override protected void handleClose() { this.cancelled++; autoDestroy(); }` | `` |
| test/t/Plain.java:22 | autoDestroy->close | `autoDestroy` | `close` |
