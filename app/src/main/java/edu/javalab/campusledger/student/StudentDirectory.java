package edu.javalab.campusledger.student;

import java.util.Comparator;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class StudentDirectory {
    private final Repository<Student> repository;

    public StudentDirectory(Repository<Student> repository) {
        this.repository = repository;
    }

    public List<Student> find() {
        return find(student -> true);
    }

    public List<Student> find(Predicate<Student> filter) {
        return repository.list().stream()
                .filter(filter)
                .sorted(Comparator.comparing(Student::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Student::getUsn))
                .collect(Collectors.toList());
    }

    public static List<Student> search(List<Student> students, String query) {
        String keyword = query.trim().toLowerCase(Locale.ROOT);
        return students.stream()
                .filter(student -> (student.getName() + " " + student.getUsn() + " " + student.getDepartment())
                        .toLowerCase(Locale.ROOT).contains(keyword))
                .collect(Collectors.toList());
    }

    public void save(Student student) throws ValidationException {
        repository.save(student);
    }

    public void delete(Student student) {
        repository.delete(student);
    }

    public static IntSummaryStatistics summarize(List<Student> students) {
        return students.stream().mapToInt(Student::getMarks).summaryStatistics();
    }

    public static void forEachAboveAverage(List<Student> students, double average, Consumer<Student> show) {
        Predicate<Student> aboveAverage = student -> student.getMarks() > average;
        Function<Student, Integer> score = Student::getMarks;
        students.stream()
                .filter(aboveAverage)
                .sorted(Comparator.comparing(score).reversed().thenComparing(Student::getName))
                .forEach(show);
    }
}
