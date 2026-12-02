package kz.ums.interfaces;

import java.util.List;
import java.util.Optional;

/** Контракт доступа к данным (CRUD). T — тип сущности, ID — тип её идентификатора. */
public interface Repository<T, ID> {

    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    void update(T entity);

    void delete(ID id);
}
