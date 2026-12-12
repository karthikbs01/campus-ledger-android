package edu.javalab.campusledger;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.sqlite.SQLiteException;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import edu.javalab.campusledger.data.StudentDatabase;
import edu.javalab.campusledger.lab.TcpExperiment;
import edu.javalab.campusledger.lab.ThreadExperiment;
import edu.javalab.campusledger.student.Person;
import edu.javalab.campusledger.student.Student;
import edu.javalab.campusledger.student.StudentDirectory;
import edu.javalab.campusledger.student.ValidationException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PAPER = 0xfff4f6f1;
    private static final int WHITE = Color.WHITE;
    private static final int INK = 0xff162923;
    private static final int MUTED = 0xff49635a;
    private static final int BORDER = 0xffd6e2da;
    private static final int GREEN = 0xff086552;
    private static final int MINT = 0xffd9f3e7;
    private static final int HERO = 0xff103b31;
    private static final int ERROR = 0xffa22a26;
    private static final int PASS_MARK = 40;
    private static final int TEXT_INPUT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
    private static final int NUMBER_INPUT = InputType.TYPE_CLASS_NUMBER;
    private static final String[] TABS = {"Students", "Insights", "Lab tools"};

    private final ExecutorService generator = Executors.newSingleThreadExecutor(task -> new Thread(task, "number-generator"));
    private final ExecutorService network = Executors.newSingleThreadExecutor(task -> new Thread(task, "tcp-client"));
    private final List<String> threadLog = new ArrayList<>();
    private StudentDatabase database;
    private StudentDirectory directory;
    private LinearLayout content;
    private int tab;
    private String query = "";
    private String chatMessage = "";
    private String chatReply = "";
    private boolean runningThreads;
    private boolean sending;
    private TextView threadOutput;
    private Button threadButton;
    private TextView chatOutput;
    private Button chatButton;
    private boolean editorOpen;
    private Student editing;
    private EditText[] fields;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        database = new StudentDatabase(this);
        directory = new StudentDirectory(database);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
        if (state != null) {
            tab = state.getInt("tab");
            query = state.getString("query", "");
            chatMessage = state.getString("chatMessage", "");
            chatReply = state.getString("chatReply", "");
            ArrayList<String> savedLog = state.getStringArrayList("threadLog");
            if (savedLog != null) {
                threadLog.addAll(savedLog);
            }
            String[] draft = state.getStringArray("draft");
            if (draft != null) {
                long id = state.getLong("editingId");
                Student student = id == 0 ? null : directory.find(entry -> entry.getId() == id)
                        .stream().findFirst().orElse(null);
                if (id == 0 || student != null) {
                    showEditor(student, draft);
                    return;
                }
            }
        }
        showTab(tab);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("tab", tab);
        state.putString("query", query);
        state.putString("chatMessage", chatMessage);
        state.putString("chatReply", sending ? "" : chatReply);
        state.putStringArrayList("threadLog", new ArrayList<>(threadLog));
        if (editorOpen) {
            state.putLong("editingId", editing == null ? 0 : editing.getId());
            String[] draft = new String[fields.length];
            for (int i = 0; i < fields.length; i++) {
                draft[i] = value(fields[i]);
            }
            state.putStringArray("draft", draft);
        }
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    private void goBack() {
        if (editorOpen) {
            hideKeyboard();
            showTab(0);
        } else if (tab != 0) {
            showTab(0);
        } else {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        generator.shutdownNow();
        network.shutdownNow();
        database.close();
        super.onDestroy();
    }

    private void createScreen(boolean navigation) {
        threadOutput = null;
        threadButton = null;
        chatOutput = null;
        chatButton = null;
        LinearLayout root = column();
        root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(8), dp(20), dp(8));
        TextView logo = label("CL", 14, WHITE, true);
        logo.setGravity(Gravity.CENTER);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        logo.setBackground(shape(GREEN, 11, 0));
        header.addView(logo, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView title = label("Campus Ledger", 19, INK, true);
        LinearLayout.LayoutParams titleLayout = weight();
        titleLayout.setMarginStart(dp(10));
        header.addView(title, titleLayout);
        if (!navigation) {
            header.addView(button("Cancel", false, ignored -> goBack()));
        }
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = column();
        content.setPadding(dp(20), dp(12), dp(20), dp(24));
        content.setFocusableInTouchMode(true);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        if (navigation) {
            LinearLayout nav = row();
            nav.setBackgroundColor(WHITE);
            nav.setPadding(dp(12), dp(6), dp(12), dp(6));
            for (int i = 0; i < TABS.length; i++) {
                int destination = i;
                Button item = button(TABS[i], false, ignored -> {
                    if (tab != destination) {
                        hideKeyboard();
                        showTab(destination);
                    }
                });
                item.setBackground(touchShape(i == tab ? MINT : WHITE, 12, 0));
                item.setSelected(i == tab);
                LinearLayout.LayoutParams slot = weight();
                slot.setMargins(dp(3), 0, dp(3), 0);
                nav.addView(item, slot);
            }
            root.addView(nav);
        }
        setContentView(root);
        content.requestFocus();
        root.requestApplyInsets();
    }

    private void showTab(int destination) {
        tab = destination;
        editorOpen = false;
        editing = null;
        fields = null;
        createScreen(true);
        switch (tab) {
            case 0: showStudents(); break;
            case 1: showInsights(); break;
            case 2: showLabs(); break;
            default: throw new IllegalArgumentException("Unknown tab: " + tab);
        }
    }

    private void showStudents() {
        List<Student> students = directory.find();
        LinearLayout hero = panel(HERO);
        add(hero, label("CLASS REGISTER", 12, 0xffb9eedb, true), 0);
        add(hero, label("Student records", 31, WHITE, true), 5);
        int total = students.size();
        add(hero, label(total + (total == 1 ? " student on record" : " students on record"),
                15, 0xffd6ece3, false), 7);
        add(content, hero, 0);
        add(content, button("+ Add student", true, ignored -> showEditor(null, null)), 14);

        if (students.isEmpty()) {
            LinearLayout empty = panel(WHITE);
            add(empty, label("Your register is empty", 19, INK, true), 0);
            add(empty, label("Add your first student or load four fictional records to try the reports.", 15, MUTED, false), 6);
            add(empty, button("Load sample records", false, ignored -> {
                try {
                    database.addSamples();
                    query = "";
                    showTab(0);
                    notice("Sample records loaded.");
                } catch (ValidationException | SQLiteException exception) {
                    notice("Sample records could not be loaded.");
                }
            }), 14);
            add(content, empty, 14);
            return;
        }

        EditText search = input("Search by name, USN or department", query, InputType.TYPE_CLASS_TEXT, 120);
        add(content, search, 14);
        LinearLayout roster = column();
        add(content, roster, 15);
        watch(search, text -> {
            query = text;
            renderRoster(roster, students);
        });
        renderRoster(roster, students);
    }

    private void renderRoster(LinearLayout roster, List<Student> students) {
        roster.removeAllViews();
        List<Student> visible = StudentDirectory.search(students, query);
        add(roster, label(visible.size() + (visible.size() == 1 ? " RESULT" : " RESULTS"), 12, MUTED, true), 0);
        if (visible.isEmpty()) {
            add(roster, label("No matching students.", 16, MUTED, false), 10);
        }
        for (Student student : visible) {
            LinearLayout card = studentCard(student);
            card.setBackground(touchShape(WHITE, 14, BORDER));
            card.setFocusable(true);
            card.setOnClickListener(ignored -> {
                hideKeyboard();
                showEditor(student, null);
            });
            add(roster, card, 8);
        }
    }

    private LinearLayout studentCard(Student student) {
        LinearLayout card = row();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(shape(WHITE, 14, BORDER));
        LinearLayout details = column();
        Person person = student;
        add(details, label(person.getName(), 17, INK, true), 0);
        add(details, label(person.describe(), 13, MUTED, false), 3);
        card.addView(details, weight());
        TextView score = label(student.getMarks() + "/100", 13, GREEN, true);
        score.setPadding(dp(8), dp(6), dp(8), dp(6));
        score.setBackground(shape(MINT, 9, 0));
        LinearLayout.LayoutParams scoreLayout = new LinearLayout.LayoutParams(-2, -2);
        scoreLayout.setMarginStart(dp(8));
        card.addView(score, scoreLayout);
        return card;
    }

    private void showEditor(Student student, String[] draft) {
        editorOpen = true;
        editing = student;
        createScreen(false);
        heading(student == null ? "Add student" : "Edit student",
                "Enter the student's details and a test mark out of 100.");
        String[] names = {"Full name", "USN", "Department", "Semester (1–8)", "Marks (0–100)"};
        int[] types = {TEXT_INPUT, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS,
                TEXT_INPUT, NUMBER_INPUT, NUMBER_INPUT};
        int[] limits = {70, 20, 50, 1, 3};
        String[] initial = draft != null ? draft : student == null ? new String[]{"", "", "", "", ""}
                : new String[]{student.getName(), student.getUsn(), student.getDepartment(),
                String.valueOf(student.getSemester()), String.valueOf(student.getMarks())};
        fields = new EditText[names.length];
        LinearLayout form = panel(WHITE);
        for (int i = 0; i < names.length; i++) {
            TextView caption = label(names[i], 14, INK, true);
            fields[i] = input("", initial[i], types[i], limits[i]);
            fields[i].setId(View.generateViewId());
            caption.setLabelFor(fields[i].getId());
            add(form, caption, i == 0 ? 0 : 14);
            add(form, fields[i], 5);
        }
        TextView issue = label("", 14, ERROR, true);
        issue.setVisibility(View.GONE);
        issue.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(form, issue, 12);
        add(content, form, 16);
        add(content, button("Save student", true, ignored -> saveStudent(issue)), 14);
        if (student != null) {
            Button delete = button("Delete student", false, ignored -> confirmDelete(student));
            delete.setTextColor(ERROR);
            add(content, delete, 8);
        }
    }

    private void saveStudent(TextView issue) {
        try {
            int semester = Integer.parseInt(value(fields[3]).trim());
            int marks = Integer.parseInt(value(fields[4]).trim());
            long id = editing == null ? 0 : editing.getId();
            String name = value(fields[0]);
            String usn = value(fields[1]);
            String department = value(fields[2]);
            Student student = id == 0 ? new Student(name, usn, department, semester, marks)
                    : new Student(id, name, usn, department, semester, marks);
            directory.save(student);
            hideKeyboard();
            query = "";
            showTab(0);
            notice(id == 0 ? "Student added." : "Student updated.");
        } catch (NumberFormatException exception) {
            showIssue(issue, "Enter whole numbers for semester and marks.");
        } catch (ValidationException exception) {
            showIssue(issue, exception.getMessage());
        } catch (SQLiteException exception) {
            showIssue(issue, "The student could not be saved. Try again.");
        }
    }

    private void confirmDelete(Student student) {
        new AlertDialog.Builder(this)
                .setTitle("Delete student?")
                .setMessage("Remove " + student.getName() + " from the class register?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    try {
                        directory.delete(student);
                        hideKeyboard();
                        showTab(0);
                        notice("Student deleted.");
                    } catch (SQLiteException exception) {
                        notice("The student could not be deleted. Try again.");
                    }
                })
                .show();
    }

    private void showInsights() {
        heading("Class insights", "Performance across all saved student records.");
        List<Student> students = directory.find();
        if (students.isEmpty()) {
            LinearLayout empty = panel(WHITE);
            add(empty, label("No marks to analyze yet", 19, INK, true), 0);
            add(empty, button("Go to students", false, ignored -> showTab(0)), 12);
            add(content, empty, 16);
            return;
        }
        IntSummaryStatistics stats = StudentDirectory.summarize(students);
        long passed = students.stream().filter(student -> student.getMarks() >= PASS_MARK).count();
        LinearLayout hero = panel(HERO);
        add(hero, label("CLASS AVERAGE", 12, 0xffb9eedb, true), 0);
        add(hero, label(String.format(Locale.getDefault(), "%.1f / 100", stats.getAverage()), 34, WHITE, true), 5);
        add(hero, label(passed + " of " + stats.getCount() + " passed  ·  Pass mark " + PASS_MARK,
                15, 0xffd6ece3, false), 7);
        add(content, hero, 16);

        List<Student> top = directory.find(student -> student.getMarks() == stats.getMax());
        add(content, label(top.size() == 1 ? "Top performer" : "Top performers", 20, INK, true), 20);
        top.forEach(student -> add(content, studentCard(student), 8));
        add(content, label("Above the class average", 20, INK, true), 20);
        List<Student> aboveAverage = new ArrayList<>();
        StudentDirectory.forEachAboveAverage(students, stats.getAverage(), aboveAverage::add);
        if (aboveAverage.isEmpty()) {
            add(content, label("All students have the same mark.", 15, MUTED, false), 8);
        }
        aboveAverage.forEach(student -> add(content, studentCard(student), 8));
    }

    private void showLabs() {
        heading("Lab tools", "Run the threading and socket experiments on this phone.");
        LinearLayout threads = panel(WHITE);
        add(threads, label("LAB 08", 12, GREEN, true), 0);
        add(threads, label("Square and cube workers", 20, INK, true), 4);
        add(threads, label("The generator sends six random values to two workers. Even values are squared. Odd values are cubed.", 15, MUTED, false), 6);
        threadButton = button("Run thread demo", true, ignored -> runThreads());
        add(threads, threadButton, 12);
        threadOutput = label("", 14, INK, false);
        threadOutput.setTypeface(Typeface.MONOSPACE);
        threadOutput.setLineSpacing(dp(5), 1);
        add(threads, threadOutput, 10);
        add(content, threads, 16);
        refreshThreadResult();

        LinearLayout chat = panel(WHITE);
        add(chat, label("LAB 10", 12, GREEN, true), 0);
        add(chat, label("TCP message exchange", 20, INK, true), 4);
        add(chat, label("Send a message to a Java socket server on this device and view its reply.", 15, MUTED, false), 6);
        EditText message = input("Type a test message", chatMessage, InputType.TYPE_CLASS_TEXT, 120);
        watch(message, text -> chatMessage = text);
        add(chat, message, 12);
        chatButton = button("Send message", true, ignored -> {
            if (chatMessage.trim().isEmpty()) {
                message.setError("Enter a test message.");
                return;
            }
            hideKeyboard();
            sendMessage(chatMessage.trim());
        });
        add(chat, chatButton, 8);
        chatOutput = label("", 14, INK, false);
        chatOutput.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(chat, chatOutput, 10);
        add(content, chat, 14);
        refreshChatResult();
    }

    private void runThreads() {
        threadLog.clear();
        runningThreads = true;
        refreshThreadResult();
        generator.execute(() -> {
            try {
                ThreadExperiment.run(line -> runOnUiThread(() -> {
                    threadLog.add(line);
                    refreshThreadResult();
                }));
            } catch (ExecutionException exception) {
                runOnUiThread(() -> threadLog.add("A worker could not finish the calculation."));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } finally {
                runOnUiThread(() -> {
                    runningThreads = false;
                    refreshThreadResult();
                });
            }
        });
    }

    private void refreshThreadResult() {
        if (threadOutput != null && !isDestroyed()) {
            threadButton.setEnabled(!runningThreads);
            threadButton.setText(runningThreads ? "Running…" : "Run thread demo");
            threadOutput.setVisibility(threadLog.isEmpty() ? View.GONE : View.VISIBLE);
            threadOutput.setText(String.join("\n", threadLog));
        }
    }

    private void sendMessage(String message) {
        sending = true;
        chatReply = "Opening local TCP connection…";
        refreshChatResult();
        network.execute(() -> {
            String reply;
            try {
                reply = TcpExperiment.send(message);
            } catch (IOException | ExecutionException exception) {
                reply = "The local TCP exchange failed. Try again.";
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
            String result = reply;
            runOnUiThread(() -> {
                sending = false;
                chatReply = result;
                refreshChatResult();
            });
        });
    }

    private void refreshChatResult() {
        if (chatOutput != null && !isDestroyed()) {
            chatButton.setEnabled(!sending);
            chatOutput.setVisibility(chatReply.isEmpty() ? View.GONE : View.VISIBLE);
            chatOutput.setText(chatReply);
        }
    }

    private void heading(String title, String subtitle) {
        add(content, label(title, 30, INK, true), 0);
        add(content, label(subtitle, 15, MUTED, false), 5);
    }

    private void showIssue(TextView issue, String message) {
        hideKeyboard();
        issue.setText(message);
        issue.setVisibility(View.VISIBLE);
        issue.post(() -> issue.requestRectangleOnScreen(
                new android.graphics.Rect(0, 0, issue.getWidth(), issue.getHeight()), false));
    }

    private void notice(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
    }

    private static String value(EditText field) {
        return field.getText().toString();
    }

    private void watch(EditText field, java.util.function.Consumer<String> change) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                change.accept(text.toString());
            }
            @Override public void afterTextChanged(Editable text) { }
        });
    }

    private LinearLayout panel(int color) {
        LinearLayout panel = column();
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setBackground(shape(color, 17, color == WHITE ? BORDER : 0));
        return panel;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private Button button(String text, boolean filled, View.OnClickListener click) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{filled ? 0xffc5dfd5 : MUTED, filled ? WHITE : GREEN}));
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setMinHeight(dp(48));
        view.setPadding(dp(10), dp(6), dp(10), dp(6));
        view.setStateListAnimator(null);
        view.setBackground(touchShape(filled ? GREEN : WHITE, 11, filled ? 0 : BORDER));
        view.setOnClickListener(click);
        return view;
    }

    private EditText input(String hint, String text, int type, int limit) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(type);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        field.setTextColor(INK);
        field.setHintTextColor(MUTED);
        field.setTextSize(16);
        field.setHint(hint);
        field.setText(text);
        field.setMinHeight(dp(48));
        field.setPadding(dp(12), dp(8), dp(12), dp(8));
        field.setBackground(shape(WHITE, 10, BORDER));
        return field;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams sizing = new LinearLayout.LayoutParams(-1, -2);
        sizing.topMargin = dp(top);
        parent.addView(child, sizing);
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        if (stroke != 0) {
            background.setStroke(dp(1), stroke);
        }
        return background;
    }

    private RippleDrawable touchShape(int color, int radius, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(0x33086552), shape(color, radius, stroke), null);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
