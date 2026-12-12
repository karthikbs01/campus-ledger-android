package edu.javalab.campusledger.student;

import java.util.List;

public interface Repository<T> {
    List<T> list();
    void save(T record) throws ValidationException;
    void delete(T record);
}
