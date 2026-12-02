package kz.ums.interfaces;

import kz.ums.exception.UmsException;

import java.util.List;
import java.util.Optional;

/**
 * Контракт доступа к данным (CRUD). T — тип сущности, ID — тип её идентификатора.
 * save и update объявляют checked UmsException: реализация может бросить его наследника
 * (например, DuplicateIinException). Реализации, которым это не нужно, могут не объявлять throws.
 */
public interface Repository<T, ID> {

    T save(T entity) throws UmsException;

    Optional<T> findById(ID id);

    List<T> findAll();

    void update(T entity) throws UmsException;

    void delete(ID id);
}
