# Overlays migration report

- roots: test
- options: dry-run=false
- files scanned: 4 (excluded: 0), files changed: 2
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 61; UNDECIDED sites (code left as it is): 6; NOTE sites (to check by hand): 3

## Counts per rule

| rule | count |
|---|---|
| autoDestroy->close | 6 |
| constant.VALIDATE->CONFIRM | 1 |
| defaultButton->setPrimaryButton | 1 |
| dialogSize->minSize.maxSize | 2 |
| dismiss(toast)->toast.close() | 1 |
| handleClose->cancel | 2 |
| handleClose-override->cancel | 2 |
| onClose(Runnable)->onClose(result) | 7 |
| popUpWidgetPush->show(window) | 7 |
| popUpWidgetPush->showPopup | 2 |
| rename.activateDefaultButton->pressPrimaryButton | 1 |
| rename.addFooterWidget->addFooter | 3 |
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
| rename.popUpWidgetPop->closeTopPopup | 2 |
| rename.pushPopup->showPopup | 1 |
| rename.setContentWidget->setContent | 1 |
| rename.setDialogSizePercent->sizePercent | 1 |
| rename.showToast->show | 1 |
| super.handleClose->close | 1 |
| theme-key.MenuPopup.frame->Menu.frame | 1 |
| type.MenuPopup->Menu | 4 |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/t/Overlays1.java:51 | `pushPopup(this.pause)` | Window.pushPopup is gone | call showPopup(widget) (or overlay.show(window)) as a statement |
| test/t/Overlays1.java:67 | `FileChooser.CANCEL` | FileChooser.CANCEL is gone | dialog.onCancel(listener), or subscribe(Popup.CLOSE, result -> ...) and test CloseResult.CANCELLED |
| test/t/Overlays1.java:79 | `plain.defaultButton(Button.create("Go"))` | Dialog.defaultButton is gone and setPrimaryButton(Button) is protected | build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm |
| test/t2/Clash.java:3 | `org.atriasoft.ewol.widget.menu.MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |
| test/t2/Clash.java:7 | `MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |
| test/t2/Clash.java:8 | `MenuPopup` | MenuPopup is Menu now, but the package t2 has a class Menu | use org.atriasoft.ewol.widget.menu.Menu (fully qualified) |

## NOTE sites

| site | old code | note | suggestion |
|---|---|---|---|
| test/t/Overlays1.java:77 | `Dialog.create()` | a dialog is as large as its content now (a content with grow() gets 80% of the window) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed |
| test/t/Overlays1.java:93 | `MenuPopup.CLOSE` | MenuPopup.CLOSE carries a CloseResult now (it was Void) | a listener typed Void breaks: prefer onClose(result -> ...) |
| test/t/OwnDialog.java:10 | `class OwnDialog extends Dialog` | a dialog is as large as its content now (a content with grow() gets 80% of the window, an explicit size is kept) | check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if the content alone is too small |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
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
| test/t/OwnDialog.java:16 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/OwnDialog.java:21 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/OwnDialog.java:26 | rename.setContentWidget->setContent | `setContentWidget` | `setContent` |
| test/t/OwnDialog.java:27 | rename.setDialogSizePercent->sizePercent | `setDialogSizePercent` | `sizePercent` |
| test/t/OwnDialog.java:30 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:31 | defaultButton->setPrimaryButton | `setDefaultButton` | `setPrimaryButton` |
| test/t/OwnDialog.java:34 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:35 | handleClose->cancel | `handleClose` | `cancel` |
| test/t/OwnDialog.java:36 | rename.addFooterWidget->addFooter | `addFooterWidget` | `addFooter` |
| test/t/OwnDialog.java:41 | dialogSize->minSize.maxSize | `setDialogSize(200, 100, 300, 200)` | `minSize(200, 100).maxSize(300, 200)` |
| test/t/OwnDialog.java:42 | handleClose->cancel | `handleClose` | `cancel` |
| test/t/OwnDialog.java:46 | handleClose-override->cancel | `protected void handleClose` | `public void cancel` |
| test/t/OwnDialog.java:48 | autoDestroy->close | `autoDestroy` | `close` |
| test/t/OwnDialog.java:54 | handleClose-override->cancel | `protected void handleClose` | `public void cancel` |
| test/t/OwnDialog.java:55 | super.handleClose->close | `super.handleClose()` | `close()` |
