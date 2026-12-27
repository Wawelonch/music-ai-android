import sys
import ctypes
from ctypes import wintypes
import webbrowser
import threading
from urllib.parse import quote_plus
import speech_recognition as sr

from PySide6.QtCore import Qt, QSettings, Signal, QObject, QSize
from PySide6.QtGui import QKeySequence, QFont, QColor
from PySide6.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QDialog, QFormLayout, QKeySequenceEdit,
    QDialogButtonBox, QSystemTrayIcon, QMenu, QSizeGrip, QFrame,
    QGraphicsDropShadowEffect, QMessageBox
)
from pynput import keyboard

YANDEX_MUSIC_URL = "https://music.yandex.ru/"
DEFAULT_BINDS = {
    "toggle": "Ctrl+Alt+Space",
    "next": "Ctrl+Alt+Right",
    "previous": "Ctrl+Alt+Left",
    "show": "Ctrl+Alt+M",
}
BIND_LABELS = {
    "toggle": "Пауза / продолжить",
    "next": "Следующий трек",
    "previous": "Предыдущий трек",
    "show": "Показать / скрыть виджет",
}
VK_MEDIA_PLAY_PAUSE = 0xB3
VK_MEDIA_NEXT_TRACK = 0xB0
VK_MEDIA_PREV_TRACK = 0xB1
KEYEVENTF_KEYUP = 0x0002
INPUT_KEYBOARD = 1


def send_media_key(vk_code: int) -> bool:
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
    user32 = ctypes.windll.user32
    sent_down = user32.SendInput(1, ctypes.byref(down), ctypes.sizeof(INPUT))
    sent_up = user32.SendInput(1, ctypes.byref(up), ctypes.sizeof(INPUT))
    return sent_down == 1 and sent_up == 1


def sequence_to_pynput(sequence: str) -> str:
    aliases = {
        "ctrl": "<ctrl>", "control": "<ctrl>", "alt": "<alt>",
        "shift": "<shift>", "meta": "<cmd>", "win": "<cmd>",
        "space": "<space>", "return": "<enter>", "enter": "<enter>",
        "esc": "<esc>", "escape": "<esc>", "tab": "<tab>",
        "backspace": "<backspace>", "delete": "<delete>",
        "left": "<left>", "right": "<right>", "up": "<up>", "down": "<down>",
        "home": "<home>", "end": "<end>", "pageup": "<page_up>",
        "pagedown": "<page_down>",
    }
    parts = []
    for part in sequence.lower().replace(" ", "").split("+"):
        if not part:
            continue
        if part in aliases:
            parts.append(aliases[part])
        elif len(part) == 1 or (part.startswith("f") and part[1:].isdigit()):
            parts.append(part)
        else:
            raise ValueError(f"Неподдерживаемая клавиша: {part}")
    if not parts or not any(not p.startswith("<") or p in ("<space>",) for p in parts):
        raise ValueError("Добавь обычную клавишу к сочетанию, например Ctrl+Alt+M")
    return "+".join(parts)


class HotkeySignals(QObject):
    triggered = Signal(str)
    failed = Signal(str)


class HotkeyManager:
    def __init__(self, signals):
        self.signals = signals
        self.listener = None

    def restart(self, bindings):
        self.stop()
        mapping = {}
        owners = {}
        try:
            for action, sequence in bindings.items():
                sequence = (sequence or "").strip()
                if not sequence:
                    continue
                hotkey = sequence_to_pynput(sequence)
                if hotkey in owners:
                    raise ValueError(
                        f"Одинаковое сочетание назначено для «{BIND_LABELS[owners[hotkey]]}» "
                        f"и «{BIND_LABELS[action]}»."
                    )
                owners[hotkey] = action
                mapping[hotkey] = (lambda a=action: self.signals.triggered.emit(a))
            if mapping:
                self.listener = keyboard.GlobalHotKeys(mapping)
                self.listener.start()
            return True, "Глобальные сочетания клавиш активны."
        except Exception as exc:
            self.stop()
            self.signals.failed.emit(str(exc))
            return False, str(exc)

    def stop(self):
        if self.listener:
            self.listener.stop()
            self.listener.join(timeout=1.0)
            self.listener = None


class VoiceSignals(QObject):
    status = Signal(str)
    command = Signal(str)
    error = Signal(str)


class VoiceListener:
    def __init__(self, signals):
        self.signals = signals
        self.stop_event = threading.Event()
        self.thread = None

    @property
    def running(self):
        return self.thread is not None and self.thread.is_alive()

    def start(self):
        if self.running:
            return
        self.stop_event.clear()
        self.thread = threading.Thread(target=self._run, name="MusicAIVoice", daemon=True)
        self.thread.start()

    def stop(self):
        self.stop_event.set()

    def _run(self):
        recognizer = sr.Recognizer()
        recognizer.dynamic_energy_threshold = True
        recognizer.pause_threshold = 0.65
        try:
            with sr.Microphone() as source:
                recognizer.adjust_for_ambient_noise(source, duration=0.6)
                self.signals.status.emit("Слушаю. Скажи команду по-русски.")
                while not self.stop_event.is_set():
                    try:
                        audio = recognizer.listen(source, timeout=1, phrase_time_limit=5)
                    except sr.WaitTimeoutError:
                        continue
                    if self.stop_event.is_set():
                        break
                    try:
                        phrase = recognizer.recognize_google(audio, language="ru-RU").strip()
                        if phrase:
                            self.signals.command.emit(phrase)
                    except sr.UnknownValueError:
                        self.signals.status.emit("Не расслышал. Повтори команду.")
                    except sr.RequestError as exc:
                        self.signals.error.emit(f"Сервис распознавания недоступен: {exc}")
                        break
        except Exception as exc:
            self.signals.error.emit(f"Не удалось включить микрофон: {exc}")
        finally:
            self.signals.status.emit("Голосовое управление выключено.")


class BindingsDialog(QDialog):
    def __init__(self, bindings, parent=None):
        super().__init__(parent)
        self.setWindowTitle("Горячие клавиши")
        self.setMinimumWidth(420)
        self.setStyleSheet("""
            QDialog { background:#15151b; color:#f5f5f7; }
            QLabel { color:#e7e7ed; font-size:13px; }
            QKeySequenceEdit { background:#24242d; border:1px solid #3a3a47;
                border-radius:9px; padding:7px; color:white; min-height:28px; }
            QPushButton { background:#292934; color:#f4f4f7; border:0;
                border-radius:9px; padding:10px 16px; }
            QPushButton:hover { background:#393946; }
        """)
        layout = QVBoxLayout(self)
        intro = QLabel("Назначь сочетания, которые будут срабатывать даже когда Music AI свёрнут или поверх другой программы.")
        intro.setWordWrap(True)
        intro.setStyleSheet("color:#a7a7b5;")
        layout.addWidget(intro)
        form = QFormLayout()
        form.setVerticalSpacing(14)
        self.edits = {}
        for key, label in BIND_LABELS.items():
            edit = QKeySequenceEdit(QKeySequence(bindings.get(key, "")))
            self.edits[key] = edit
            form.addRow(label, edit)
        layout.addLayout(form)
        note = QLabel("Совет: используй Ctrl + Alt + клавиша, чтобы не конфликтовать с командами игр и программ.")
        note.setWordWrap(True)
        note.setStyleSheet("color:#8f8f9e;font-size:11px;")
        layout.addWidget(note)
        buttons = QDialogButtonBox(QDialogButtonBox.Save | QDialogButtonBox.Cancel)
        buttons.accepted.connect(self.accept)
        buttons.rejected.connect(self.reject)
        layout.addWidget(buttons)

    def values(self):
        return {
            key: edit.keySequence().toString(QKeySequence.SequenceFormat.PortableText)
            for key, edit in self.edits.items()
        }


class MusicAIWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self.settings = QSettings("MusicAI", "DesktopCompanion")
        self.bindings = {
            key: str(self.settings.value(f"hotkeys/{key}", value))
            for key, value in DEFAULT_BINDS.items()
        }
        self.signals = HotkeySignals()
        self.signals.triggered.connect(self.handle_hotkey)
        self.signals.failed.connect(lambda message: self.set_status("Ошибка горячих клавиш: " + message, False))
        self.hotkeys = HotkeyManager(self.signals)
        self.voice_signals = VoiceSignals()
        self.voice_signals.status.connect(lambda message: self.set_status(message, True))
        self.voice_signals.command.connect(self.handle_voice_command)
        self.voice_signals.error.connect(lambda message: self.set_status(message, False))
        self.voice_listener = VoiceListener(self.voice_signals)
        self._drag_offset = None
        self.setWindowTitle("Music AI")
        self.setWindowFlags(
            Qt.WindowType.FramelessWindowHint |
            Qt.WindowType.WindowStaysOnTopHint |
            Qt.WindowType.Tool
        )
        self.setMinimumSize(QSize(300, 340))
        self.resize(
            int(self.settings.value("window/width", 390)),
            int(self.settings.value("window/height", 500))
        )

        root = QWidget()
        root.setObjectName("root")
        root.setStyleSheet("""
            QWidget#root {
                background:#101016; color:#f7f7fb;
                border:1px solid #343440; border-radius:22px;
            }
            QLabel { color:#f7f7fb; border:0; background:transparent; }
            QLabel#muted { color:#a3a3b2; }
            QLabel#eyebrow { color:#b9b9c8; font-size:10px; font-weight:800; letter-spacing:1px; }
            QLabel#brand { font-size:18px; font-weight:900; }
            QLabel#track { font-size:18px; font-weight:800; }
            QPushButton {
                background:#24242e; color:#f6f6fa; border:1px solid #363643;
                border-radius:13px; padding:11px 13px; font-size:12px; font-weight:700;
            }
            QPushButton:hover { background:#32323e; border-color:#555565; }
            QPushButton:pressed { background:#1b1b23; }
            QPushButton#accent {
                color:#141414; border:0; background:#f5d547;
                font-size:13px; font-weight:900;
            }
            QPushButton#accent:hover { background:#ffe36a; }
            QPushButton#play {
                color:#171717; border:0; border-radius:22px;
                background:#f5d547; font-size:15px; font-weight:900;
            }
            QPushButton#play:hover { background:#ffe36a; }
            QPushButton#icon { font-size:16px; padding:7px; border-radius:10px; }
            QFrame#hero { background:#1b1b25; border:1px solid #343443; border-radius:18px; }
            QFrame#section { background:#171720; border:1px solid #2e2e39; border-radius:16px; }
        """)
        layout = QVBoxLayout(root)
        layout.setContentsMargins(17, 15, 17, 12)
        layout.setSpacing(13)

        header = QHBoxLayout()
        brand_col = QVBoxLayout()
        brand = QLabel("MUSIC AI")
        brand.setObjectName("brand")
        brand.setCursor(Qt.CursorShape.SizeAllCursor)
        brand.mousePressEvent = self._start_drag
        brand.mouseMoveEvent = self._drag_window
        brand.mouseReleaseEvent = self._stop_drag
        eyebrow = QLabel("YOUR MUSIC, YOUR SHORTCUTS")
        eyebrow.setObjectName("eyebrow")
        eyebrow.setCursor(Qt.CursorShape.SizeAllCursor)
        eyebrow.mousePressEvent = self._start_drag
        eyebrow.mouseMoveEvent = self._drag_window
        eyebrow.mouseReleaseEvent = self._stop_drag
        brand_col.addWidget(brand)
        brand_col.addWidget(eyebrow)
        header.addLayout(brand_col, 1)
        self.hotkey_badge = QLabel("●  HOTKEYS ON")
        self.hotkey_badge.setStyleSheet("color:#9ed9a6;font-size:10px;font-weight:800;")
        header.addWidget(self.hotkey_badge, 0, Qt.AlignmentFlag.AlignVCenter)
        settings_btn = QPushButton("⚙")
        settings_btn.setObjectName("icon")
        settings_btn.setFixedSize(38, 38)
        settings_btn.setToolTip("Настроить горячие клавиши")
        settings_btn.clicked.connect(self.open_bindings)
        header.addWidget(settings_btn)
        hide_btn = QPushButton("—")
        hide_btn.setObjectName("icon")
        hide_btn.setFixedSize(38, 38)
        hide_btn.setToolTip("Свернуть в трей")
        hide_btn.clicked.connect(self.hide)
        header.addWidget(hide_btn)
        layout.addLayout(header)

        hero = QFrame()
        hero.setObjectName("hero")
        hero_layout = QVBoxLayout(hero)
        hero_layout.setContentsMargins(16, 16, 16, 16)
        hero_layout.setSpacing(8)
        hero_eyebrow = QLabel("СЕЙЧАС В ТВОЁМ ПЛЕЕРЕ")
        hero_eyebrow.setObjectName("eyebrow")
        hero_layout.addWidget(hero_eyebrow)
        self.track_title = QLabel("Управляй музыкой")
        self.track_title.setObjectName("track")
        self.track_title.setWordWrap(True)
        hero_layout.addWidget(self.track_title)
        self.track_subtitle = QLabel("Команды отправляются активному медиаплееру Windows")
        self.track_subtitle.setObjectName("muted")
        self.track_subtitle.setWordWrap(True)
        hero_layout.addWidget(self.track_subtitle)
        controls = QHBoxLayout()
        controls.setSpacing(10)
        prev_btn = QPushButton("⏮")
        prev_btn.setFixedHeight(52)
        prev_btn.clicked.connect(lambda: self.send_action(VK_MEDIA_PREV_TRACK, "Предыдущий трек"))
        self.play_btn = QPushButton("▶   Воспроизвести / пауза")
        self.play_btn.setObjectName("play")
        self.play_btn.setMinimumHeight(52)
        self.play_btn.clicked.connect(lambda: self.send_action(VK_MEDIA_PLAY_PAUSE, "Воспроизведение / пауза"))
        next_btn = QPushButton("⏭")
        next_btn.setFixedHeight(52)
        next_btn.clicked.connect(lambda: self.send_action(VK_MEDIA_NEXT_TRACK, "Следующий трек"))
        controls.addWidget(prev_btn)
        controls.addWidget(self.play_btn, 1)
        controls.addWidget(next_btn)
        hero_layout.addLayout(controls)
        layout.addWidget(hero)

        browser = QPushButton("♫     Открыть Яндекс Музыку")
        browser.setObjectName("accent")
        browser.setMinimumHeight(48)
        browser.clicked.connect(self.open_yandex_music)
        layout.addWidget(browser)

        self.voice_btn = QPushButton("🎙   Включить голосовое управление")
        self.voice_btn.setMinimumHeight(46)
        self.voice_btn.clicked.connect(self.toggle_voice)
        layout.addWidget(self.voice_btn)

        section = QFrame()
        section.setObjectName("section")
        section_layout = QVBoxLayout(section)
        section_layout.setContentsMargins(14, 12, 14, 12)
        section_layout.setSpacing(8)
        section_header = QHBoxLayout()
        section_eyebrow = QLabel("ГОРЯЧИЕ КЛАВИШИ")
        section_eyebrow.setObjectName("eyebrow")
        section_header.addWidget(section_eyebrow)
        section_header.addStretch()
        edit_link = QPushButton("Изменить")
        edit_link.setFlat(True)
        edit_link.setStyleSheet("color:#f5d547;background:transparent;border:0;padding:3px;")
        edit_link.clicked.connect(self.open_bindings)
        section_header.addWidget(edit_link)
        section_layout.addLayout(section_header)
        self.bind_summary = QLabel()
        self.bind_summary.setWordWrap(True)
        self.bind_summary.setStyleSheet("color:#c3c3cf;font-size:12px;line-height:1.5;")
        section_layout.addWidget(self.bind_summary)
        layout.addWidget(section)

        self.status = QLabel("Запускаю глобальные сочетания клавиш…")
        self.status.setObjectName("muted")
        self.status.setWordWrap(True)
        self.status.setStyleSheet("font-size:11px;")
        layout.addWidget(self.status)
        footer = QHBoxLayout()
        footer.addWidget(QLabel("Перетаскивай за заголовок  ·  Меняй размер за угол", objectName="muted"), 1)
        grip = QSizeGrip(root)
        grip.setToolTip("Потяни, чтобы изменить размер виджета")
        grip.setStyleSheet("background:transparent;")
        footer.addWidget(grip, 0, Qt.AlignmentFlag.AlignRight | Qt.AlignmentFlag.AlignBottom)
        layout.addLayout(footer)
        self.setCentralWidget(root)

        shadow = QGraphicsDropShadowEffect(self)
        shadow.setBlurRadius(30)
        shadow.setOffset(0, 8)
        shadow.setColor(QColor("#000000"))
        root.setGraphicsEffect(shadow)

        self.tray = QSystemTrayIcon(self)
        self.tray.setToolTip("Music AI")
        menu = QMenu()
        menu.addAction("Показать виджет", self.show_panel)
        menu.addAction("Открыть Яндекс Музыку", self.open_yandex_music)
        menu.addSeparator()
        menu.addAction("Выход", self.quit_app)
        self.tray.setContextMenu(menu)
        self.tray.activated.connect(
            lambda reason: self.show_panel()
            if reason == QSystemTrayIcon.ActivationReason.Trigger else None
        )
        self.tray.show()

        ok, message = self.hotkeys.restart(self.bindings)
        self.set_status(message, ok)
        self.update_bind_summary()
        saved_x = self.settings.value("window/x")
        saved_y = self.settings.value("window/y")
        if saved_x is not None and saved_y is not None:
            self.move(int(saved_x), int(saved_y))
        else:
            self.move_to_corner()
        self.show()

    def set_status(self, message, ok=True):
        self.status.setText(message)
        self.hotkey_badge.setText("●  HOTKEYS ON" if ok else "●  HOTKEYS ERROR")
        self.hotkey_badge.setStyleSheet(
            "color:#9ed9a6;font-size:10px;font-weight:800;" if ok
            else "color:#ff8585;font-size:10px;font-weight:800;"
        )

    def update_bind_summary(self):
        rows = [f"{BIND_LABELS[key]}  ·  {value or 'не назначено'}"
                for key, value in self.bindings.items()]
        self.bind_summary.setText("\n".join(rows))

    def send_action(self, vk, label):
        if send_media_key(vk):
            self.set_status(f"Команда отправлена: {label}. Она управляет активным медиаплеером Windows.", True)
        else:
            self.set_status("Windows не приняла медиаклавишу. Проверь активный медиаплеер.", False)

    def _start_drag(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            self._drag_offset = event.globalPosition().toPoint() - self.frameGeometry().topLeft()

    def _drag_window(self, event):
        if self._drag_offset is not None and event.buttons() & Qt.MouseButton.LeftButton:
            self.move(event.globalPosition().toPoint() - self._drag_offset)

    def _stop_drag(self, event):
        self._drag_offset = None

    def move_to_corner(self):
        screen = QApplication.primaryScreen()
        if screen:
            area = screen.availableGeometry()
            self.move(area.right() - self.width() - 24, area.top() + 90)

    def show_panel(self):
        self.show()
        self.raise_()
        self.activateWindow()
        self.force_topmost()

    def force_topmost(self):
        if sys.platform == "win32" and self.isVisible():
            hwnd = int(self.winId())
            ctypes.windll.user32.SetWindowPos(
                hwnd, -1, 0, 0, 0, 0, 0x0002 | 0x0001 | 0x0040
            )

    def showEvent(self, event):
        super().showEvent(event)
        self.force_topmost()

    def open_yandex_music(self):
        webbrowser.open(YANDEX_MUSIC_URL)
        self.set_status("Яндекс Музыка открывается в браузере. Горячие клавиши посылают медиакоманды Windows.", True)

    def toggle_voice(self):
        if self.voice_listener.running:
            self.voice_listener.stop()
            self.voice_btn.setText("🎙   Включить голосовое управление")
            self.set_status("Останавливаю прослушивание…", True)
        else:
            self.voice_btn.setText("■   Выключить голосовое управление")
            self.set_status("Подключаю микрофон…", True)
            self.voice_listener.start()

    def handle_voice_command(self, phrase):
        normalized = phrase.lower().replace("ё", "е").strip(" .,!?:;")
        self.set_status(f"Распознано: «{phrase}»", True)
        if any(word in normalized for word in ("пауза", "останови", "остановить", "продолжи", "играй", "воспроизведи", "включи музыку")):
            self.send_action(VK_MEDIA_PLAY_PAUSE, "Воспроизведение / пауза")
        elif any(word in normalized for word in ("следующий", "дальше", "следующий трек")):
            self.send_action(VK_MEDIA_NEXT_TRACK, "Следующий трек")
        elif any(word in normalized for word in ("предыдущий", "назад", "прошлый трек")):
            self.send_action(VK_MEDIA_PREV_TRACK, "Предыдущий трек")
        elif any(word in normalized for word in ("открой яндекс", "открой музыку", "запусти яндекс")):
            self.open_yandex_music()
        elif any(word in normalized for word in ("покажи окно", "покажи виджет", "открой окно")):
            self.show_panel()
        elif any(word in normalized for word in ("скрой окно", "скрой виджет", "спрячь окно")):
            self.hide()
        elif normalized.startswith(("найди ", "поиск ", "включи ", "поставь ")):
            query = normalized
            for prefix in ("найди ", "поиск ", "включи ", "поставь "):
                if query.startswith(prefix):
                    query = query[len(prefix):]
                    break
            if query:
                webbrowser.open(YANDEX_MUSIC_URL + "search?text=" + quote_plus(query))
                self.set_status(f"Открыл поиск Яндекс Музыки: {query}", True)
        else:
            self.set_status(f"Команда не распознана: «{phrase}». Скажи «пауза», «дальше» или «найди …».", False)

    def handle_hotkey(self, action):
        if action == "toggle":
            self.send_action(VK_MEDIA_PLAY_PAUSE, "Воспроизведение / пауза")
        elif action == "next":
            self.send_action(VK_MEDIA_NEXT_TRACK, "Следующий трек")
        elif action == "previous":
            self.send_action(VK_MEDIA_PREV_TRACK, "Предыдущий трек")
        elif action == "show":
            self.hide() if self.isVisible() else self.show_panel()

    def open_bindings(self):
        dialog = BindingsDialog(self.bindings, self)
        if dialog.exec() == QDialog.DialogCode.Accepted:
            new_bindings = dialog.values()
            try:
                for value in new_bindings.values():
                    if value:
                        sequence_to_pynput(value)
                ok, message = self.hotkeys.restart(new_bindings)
                if not ok:
                    self.hotkeys.restart(self.bindings)
                    QMessageBox.warning(self, "Не удалось назначить клавиши", message)
                    return
            except ValueError as exc:
                QMessageBox.warning(self, "Проверь сочетания", str(exc))
                return
            self.bindings = new_bindings
            for key, value in self.bindings.items():
                self.settings.setValue(f"hotkeys/{key}", value)
            self.update_bind_summary()
            self.set_status("Новые глобальные сочетания сохранены и активированы.", True)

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

    def quit_app(self):
        self.voice_listener.stop()
        self.hotkeys.stop()
        self.tray.hide()
        QApplication.quit()


def main():
    app = QApplication(sys.argv)
    app.setApplicationName("Music AI")
    app.setQuitOnLastWindowClosed(False)
    app.setFont(QFont("Segoe UI", 10))
    window = MusicAIWindow()
    app.aboutToQuit.connect(window.hotkeys.stop)
    app.aboutToQuit.connect(window.voice_listener.stop)
    sys.exit(app.exec())


if __name__ == "__main__":
    main()
