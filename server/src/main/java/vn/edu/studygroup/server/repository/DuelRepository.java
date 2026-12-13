package vn.edu.studygroup.server.repository;

import vn.edu.studygroup.server.repository.impl.JdbcDuelRepository;

/** Persistence boundary for quiz banks, group rooms and score history. */
public interface DuelRepository {
    @FunctionalInterface interface Work<T> { T run(JdbcDuelRepository.Tx tx) throws Exception; }
    <T> T transaction(Work<T> work) throws Exception;
}
