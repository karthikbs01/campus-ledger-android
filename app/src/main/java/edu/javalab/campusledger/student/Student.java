package edu.javalab.campusledger.student;

import java.util.Locale;

public final class Student extends Person {
    private final long id;
    private final String usn;
    private final String department;
    private final int semester;
    private final int marks;

    public Student(String name, String usn, String department, int semester, int marks)
            throws ValidationException {
        this(0, name, usn, department, semester, marks);
    }

    public Student(long id, String name, String usn, String department, int semester, int marks)
            throws ValidationException {
        super(required(name, "Name", 70));
        this.id = id;
        this.usn = required(usn, "USN", 20).toUpperCase(Locale.ROOT);
        this.department = required(department, "Department", 50);
        if (!this.usn.matches("[A-Z0-9-]+")) {
            throw new ValidationException("USN can contain letters, digits and hyphens.");
        }
        if (semester < 1 || semester > 8) {
            throw new ValidationException("Semester must be between 1 and 8.");
        }
        if (marks < 0 || marks > 100) {
            throw new ValidationException("Marks must be between 0 and 100.");
        }
        this.semester = semester;
        this.marks = marks;
    }

    private static String required(String value, String field, int maxLength) throws ValidationException {
        String cleaned = value.trim();
        if (cleaned.isEmpty() || cleaned.length() > maxLength) {
            throw new ValidationException(field + " must contain 1–" + maxLength + " characters.");
        }
        return cleaned;
    }

    public long getId() { return id; }
    public String getUsn() { return usn; }
    public String getDepartment() { return department; }
    public int getSemester() { return semester; }
    public int getMarks() { return marks; }

    @Override
    public String describe() {
        return usn + "  ·  " + department + "  ·  Sem " + semester;
    }
}
