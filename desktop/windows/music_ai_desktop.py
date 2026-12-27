import sys
import ctypes
from ctypes import wintypes

from PySide6.QtCore import Qt, QSettings, Signal, QObject
from PySide6.QtGui import QKeySequence, QShortcut
from PySide6.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QDialog, QFormLayout, QKeySequenceEdit,
    QDialogButtonBox, QSystemTrayIcon, QMenu, QSizeGrip
)
from pynput import keyboard

YANDEX_MUSIC_URL = "https://music.yandex.ru/"
DEFAULT_BINDS = {
    "toggle": "<ctrl>+<alt>+<space>",
    "next": "<ctrl>+<alt>+<right>",
    "previous": "<ctrl>+<alt>+<left>",
    "show": "<ctrl>+<alt>+<m>",
}

VK_MEDIA_PLAY_PAUSE = 0xB3
VK_MEDIA_NEXT_TRACK = 0xB0
VK_MEDIA_PREV_TRACK = 0xB1
KEYEVENTF_KEYUP = 0x0002
INPUT_KEYBOARD = 1


class HotkeySignals(QObject):
    triggered = Signal(str)


def send_media_key(vk_code: int) -> None:
    class KEYBDINPUT(ctypes.Structure):
        _fields_ = [
            ("wVk", wintypes.WORD), ("wScan", wintypes.WORD),
            ("dwFlags", wintypes.DWORD), ("time", wintypes.DWORD),
            ("dwExtraInfo", ctypes.POINTER(ctypes.c_ulong)),
        ]

    class INPUT_UNION(ctypes.Union):
        _fields_ = [("ki", KEYBDINPUT)]

    class INPUT(ctypes.Structure):
        _fields_ = [("type", wintypes.DWORD), ("union", INPUT_UNION)]

    extra = ctypes.c_ulong(0)
    down = INPUT(INPUT_KEYBOARD, INPUT_UNION(KEYBDINPUT(vk_code, 0, 0, 0, ctypes.pointer(extra))))
    up = INPUT(INPUT_KEYBOARD, INPUT_UNION(KEYBDINPUT(vk_code, 0, KEYEVENTF_KEYUP, 0, ctypes.pointer(extra))))
    ctypes.windll.user32.SendInput(1, ctypes.byref(down), ctypes.sizeof(INPUT))
    ctypes.windll.user32.SendInput(1, ctypes.byref(up), ctypes.sizeof(INPUT))


def sequence_to_pynput(sequence: str) -> str:
    text = sequence.lower().replace(" ", "")
    aliases = {
        "ctrl": "<ctrl>", "alt": "<alt>", "shift": "<shift>",
        "meta": "<cmd>", "win": "<cmd>", "space": "<space>",
        "return": "<enter>", "enter": "<enter>",
        "left": "<left>", "right": "<right>", "up": "<up>", "down": "<down>",
    }
    parts = []
    for part in text.split("+"):
        if not part:
            continue
        parts.append(aliases.get(part, f"<{part}>" if part.startswith("f") and part[1:].isdigit() else part))
    return "+".join(parts)


class HotkeyManager:
    def __init__(self, callback):
        self.callback = callback
        self.listener = None

    def restart(self, bindings):
        if self.listener:
            self.listener.stop()
            self.listener = None
        mapping = {}
        for action, sequence in bindings.items():
            if sequence:
                mapping[sequence_to_pynput(sequence)] = (lambda a=action: self.callback(a))
        if mapping:
            try:
                self.listener = keyboard.GlobalHotKeys(mapping)
                self.listener.start()
            except Exception as exc:
                print(f"Global hotkeys could not be registered: {exc}")


class BindingsDialog(QDialog):
    def __init__(self, bindings, parent=None):
        super().__init__(parent)
        self.setWindowTitle("Привязка клавиш")
        self.setMinimumWidth(360)
        layout = QFormLayout(self)
        self.edits = {}
        labels = {
            "toggle": "Пауза / продолжить",
            "next": "Следующий трек",
            "previous": "Предыдущий трек",
            "show": "Показать / скрыть панель",
        }
        for key, label in labels.items():
            edit = QKeySequenceEdit(QKeySequence(bindings.get(key, "")))
            self.edits[key] = edit
            layout.addRow(label, edit)
        buttons = QDialogButtonBox(QDialogButtonBox.Save | QDialogButtonBox.Cancel)
        buttons.accepted.connect(self.accept)
        buttons.rejected.connect(self.reject)
        layout.addRow(buttons)

    def values(self):
        return {key: edit.keySequence().toString(QKeySequence.PortableText)
                for key, edit in self.edits.items()}


class MusicAIWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self.settings = QSettings("MusicAI", "DesktopCompanion")
        self.bindings = dict(DEFAULT_BINDS)
        for key in self.bindings:
            self.bindings[key] = self.settings.value(f"hotkeys/{key}", self.bindings[key])
        self.signals = HotkeySignals()
        self.signals.triggered.connect(self.handle_hotkey)
        self.hotkeys = HotkeyManager(self.signals.triggered.emit)
        self.setWindowTitle("Music AI")
        self.setWindowFlags(
            Qt.WindowType.FramelessWindowHint |
            Qt.WindowType.WindowStaysOnTopHint |
            Qt.WindowType.Tool
        )
        self.setAttribute(Qt.WidgetAttribute.WA_TranslucentBackground, False)
        self.setMinimumSize(230, 170)
        self.resize(int(self.settings.value("window/width", 310)), int(self.settings.value("window/height", 245)))

        root = QWidget()
        root.setObjectName("root")
        root.setStyleSheet("""
            QWidget#root { background:#151515; color:#f5f5f5;
                border:1px solid #3a3a3a; border-radius:16px; }
            QLabel { color:#f5f5f5; border:0; }
            QPushButton { background:#292929; color:#f5f5f5; border:0;
                border-radius:10px; padding:11px; font-weight:600; }
            QPushButton:hover { background:#3a3a3a; }
            QPushButton#accent { background:#ffd400; color:#111; }
        """)
        layout = QVBoxLayout(root)
        layout.setContentsMargins(15, 13, 15, 14)
        layout.setSpacing(9)

        header = QHBoxLayout()
        title = QLabel("♫  MUSIC AI  ·  перетащи для перемещения")
        title.setStyleSheet("font-size:12px;font-weight:800;color:#ffd400;")
        title.setCursor(Qt.CursorShape.SizeAllCursor)
        title.mousePressEvent = lambda event: self._start_drag(event)
        title.mouseMoveEvent = lambda event: self._drag_window(event)
        title.mouseReleaseEvent = lambda event: self._stop_drag(event)
        header.addWidget(title, 1)
        header.addStretch()
        settings_btn = QPushButton("⚙")
        settings_btn.setFixedWidth(38)
        settings_btn.clicked.connect(self.open_bindings)
        header.addWidget(settings_btn)
        close_btn = QPushButton("×")
        close_btn.setFixedWidth(34)
        close_btn.clicked.connect(self.hide)
        header.addWidget(close_btn)
        layout.addLayout(header)

        self.status = QLabel("Управление активным медиаплеером Windows")
        self.status.setWordWrap(True)
        self.status.setStyleSheet("color:#aaa;font-size:11px;")
        layout.addWidget(self.status)

        row = QHBoxLayout()
        prev_btn = QPushButton("⏮")
        play_btn = QPushButton("▶ / ⏸")
        play_btn.setObjectName("accent")
        next_btn = QPushButton("⏭")
        for button in (prev_btn, play_btn, next_btn):
            button.setMinimumHeight(48)
            row.addWidget(button)
        prev_btn.clicked.connect(lambda: send_media_key(VK_MEDIA_PREV_TRACK))
        play_btn.clicked.connect(lambda: send_media_key(VK_MEDIA_PLAY_PAUSE))
        next_btn.clicked.connect(lambda: send_media_key(VK_MEDIA_NEXT_TRACK))
        layout.addLayout(row)

        open_btn = QPushButton("Открыть Яндекс Музыку в браузере")
        open_btn.setMinimumHeight(42)
        open_btn.setObjectName("accent")
        open_btn.clicked.connect(self.open_yandex_music)
        layout.addWidget(open_btn)

        hint = QLabel("Глобальные клавиши работают, даже когда браузер в фокусе или открыт в F11. Оверлей остаётся поверх обычного полноэкранного окна браузера.")
        hint.setWordWrap(True)
        hint.setStyleSheet("color:#999;font-size:10px;")
        layout.addWidget(hint)
        footer = QHBoxLayout()
        footer.addStretch()
        grip = QSizeGrip(root)
        grip.setToolTip("Изменить размер панели")
        footer.addWidget(grip, 0, Qt.AlignmentFlag.AlignRight)
        layout.addLayout(footer)
        self.setCentralWidget(root)

        self.tray = QSystemTrayIcon(self)
        self.tray.setToolTip("Music AI")
        menu = QMenu()
        menu.addAction("Показать", self.show_panel)
        menu.addAction("Открыть Яндекс Музыку", self.open_yandex_music)
        menu.addAction("Выход", QApplication.quit)
        self.tray.setContextMenu(menu)
        self.tray.activated.connect(lambda reason: self.show_panel()
                                    if reason == QSystemTrayIcon.ActivationReason.Trigger else None)
        self.tray.show()

        self.hotkeys.restart(self.bindings)
        saved_x = self.settings.value("window/x")
        saved_y = self.settings.value("window/y")
        if saved_x is not None and saved_y is not None:
            self.move(int(saved_x), int(saved_y))
        else:
            self.move_to_corner()
        self.show()

    def _start_drag(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            self._drag_offset = event.globalPosition().toPoint() - self.frameGeometry().topLeft()

    def _drag_window(self, event):
        if getattr(self, "_drag_offset", None) is not None and event.buttons() & Qt.MouseButton.LeftButton:
            self.move(event.globalPosition().toPoint() - self._drag_offset)

    def _stop_drag(self, event):
        self._drag_offset = None

    def move_to_corner(self):
        screen = QApplication.primaryScreen()
        if screen:
            area = screen.availableGeometry()
            self.move(area.right() - self.width() - 22, area.top() + 90)

    def show_panel(self):
        self.show()
        self.raise_()
        self.activateWindow()
        self.force_topmost()

    def force_topmost(self):
        if sys.platform == "win32" and self.isVisible():
            hwnd = int(self.winId())
            HWND_TOPMOST = -1
            SWP_NOMOVE = 0x0002
            SWP_NOSIZE = 0x0001
            SWP_SHOWWINDOW = 0x0040
            ctypes.windll.user32.SetWindowPos(
                hwnd, HWND_TOPMOST, 0, 0, 0, 0,
                SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW
            )

    def showEvent(self, event):
        super().showEvent(event)
        self.force_topmost()

    def open_yandex_music(self):
        import webbrowser
        webbrowser.open(YANDEX_MUSIC_URL)
        self.status.setText("Открыта Яндекс Музыка. Управление отправляется активному медиасеансу браузера.")

    def handle_hotkey(self, action):
        if action == "toggle":
            send_media_key(VK_MEDIA_PLAY_PAUSE)
        elif action == "next":
            send_media_key(VK_MEDIA_NEXT_TRACK)
        elif action == "previous":
            send_media_key(VK_MEDIA_PREV_TRACK)
        elif action == "show":
            if self.isVisible():
                self.hide()
            else:
                self.show_panel()

    def open_bindings(self):
        dialog = BindingsDialog(self.bindings, self)
        if dialog.exec() == QDialog.DialogCode.Accepted:
            self.bindings = dialog.values()
            for key, value in self.bindings.items():
                self.settings.setValue(f"hotkeys/{key}", value)
            self.hotkeys.restart(self.bindings)
            self.status.setText("Глобальные клавиши сохранены.")

    def resizeEvent(self, event):
        super().resizeEvent(event)
        self.settings.setValue("window/width", self.width())
        self.settings.setValue("window/height", self.height())

    def moveEvent(self, event):
        super().moveEvent(event)
        self.settings.setValue("window/x", self.x())
        self.settings.setValue("window/y", self.y())

    def closeEvent(self, event):
        event.ignore()
        self.hide()


def main():
    app = QApplication(sys.argv)
    app.setApplicationName("Music AI")
    app.setQuitOnLastWindowClosed(False)
    window = MusicAIWindow()
    sys.exit(app.exec())


if __name__ == "__main__":
    main()
