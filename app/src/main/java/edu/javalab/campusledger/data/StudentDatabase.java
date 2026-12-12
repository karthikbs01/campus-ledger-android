package edu.javalab.campusledger.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import edu.javalab.campusledger.student.Repository;
import edu.javalab.campusledger.student.Student;
import edu.javalab.campusledger.student.ValidationException;

import java.util.ArrayList;
import java.util.List;

public final class StudentDatabase extends SQLiteOpenHelper implements Repository<Student> {
    private static final String[] COLUMNS = {"id", "name", "usn", "department", "semester", "marks"};

    public StudentDatabase(Context context) {
        super(context.getApplicationContext(), "campus-ledger.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE students (id INTEGER PRIMARY KEY, name TEXT NOT NULL, "
                + "usn TEXT NOT NULL COLLATE NOCASE UNIQUE, department TEXT NOT NULL, "
                + "semester INTEGER NOT NULL CHECK (semester BETWEEN 1 AND 8), "
                + "marks INTEGER NOT NULL CHECK (marks BETWEEN 0 AND 100))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing student database migration.");
    }

    @Override
    public List<Student> list() {
        List<Student> students = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("students", COLUMNS, null, null, null, null, null)) {
            while (cursor.moveToNext()) {
                students.add(new Student(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getInt(4), cursor.getInt(5)));
            }
        } catch (ValidationException exception) {
            throw new IllegalStateException("A stored student record is invalid.", exception);
        }
        return students;
    }

    @Override
    public void save(Student student) throws ValidationException {
        ContentValues values = new ContentValues();
        values.put("name", student.getName());
        values.put("usn", student.getUsn());
        values.put("department", student.getDepartment());
        values.put("semester", student.getSemester());
        values.put("marks", student.getMarks());
        try {
            SQLiteDatabase db = getWritableDatabase();
            if (student.getId() == 0) {
                db.insertOrThrow("students", null, values);
            } else if (db.update("students", values, "id = ?", idArgument(student)) == 0) {
                throw new ValidationException("This student record no longer exists.");
            }
        } catch (SQLiteConstraintException exception) {
            throw new ValidationException("A student with that USN already exists.");
        }
    }

    @Override
    public void delete(Student student) {
        getWritableDatabase().delete("students", "id = ?", idArgument(student));
    }

    public void addSamples() throws ValidationException {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (list().isEmpty()) {
                save(new Student("Aditi Rao", "DEMO001", "AI & ML", 3, 92));
                save(new Student("Kabir Singh", "DEMO002", "Computer Science", 3, 76));
                save(new Student("Meera Shah", "DEMO003", "AI & ML", 3, 85));
                save(new Student("Nikhil Das", "DEMO004", "Computer Science", 3, 61));
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static String[] idArgument(Student student) {
        return new String[]{Long.toString(student.getId())};
    }
}
