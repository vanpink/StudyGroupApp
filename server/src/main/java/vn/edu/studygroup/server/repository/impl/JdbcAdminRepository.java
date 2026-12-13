package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.server.repository.Database;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/** Read models and atomic admin writes. No password, token or message content leaves this repository. */
public final class JdbcAdminRepository {
    private static final String QUIZ_CATALOG_OWNER = "__studygroup_quiz_bank_seed__";
    public record User(long id,String username,String fullName,long lockedUntil) { }
    public record Group(long id,String name,long members,long messages) { }
    public record Totals(long users,long groups) { }
    public record ResourceTotals(long documents,long tasks) { }
    public ResourceTotals resourceTotals() throws SQLException {
        try(var c=database.openConnection();var s=c.prepareStatement("SELECT (SELECT count(*) FROM documents),(SELECT count(*) FROM tasks)");var r=s.executeQuery()){r.next();return new ResourceTotals(r.getLong(1),r.getLong(2));}
    }
    private final Database database;
    public JdbcAdminRepository(Database database){this.database=database;}
    public Totals totals() throws SQLException {
        try(var c=database.openConnection();var s=c.prepareStatement("SELECT (SELECT count(*) FROM users WHERE username<>?),(SELECT count(*) FROM study_groups)")){s.setString(1,QUIZ_CATALOG_OWNER);try(var r=s.executeQuery()){r.next();return new Totals(r.getLong(1),r.getLong(2));}}
    }
    public long messagesSince(long start) throws SQLException {
        try(var c=database.openConnection();var s=c.prepareStatement("SELECT count(*) FROM messages WHERE created_at>=?")){s.setLong(1,start);try(var r=s.executeQuery()){return r.next()?r.getLong(1):0;}}
    }
    public List<User> users() throws SQLException {
        List<User> result=new ArrayList<>();try(var c=database.openConnection();var s=c.prepareStatement("SELECT id,username,full_name,locked_until FROM users WHERE username<>? ORDER BY id DESC LIMIT 1000")){s.setString(1,QUIZ_CATALOG_OWNER);try(var r=s.executeQuery()){while(r.next())result.add(new User(r.getLong(1),r.getString(2),r.getString(3),r.getLong(4)));}}return List.copyOf(result);
    }
    public String username(long id) throws SQLException {
        try(var c=database.openConnection();var s=c.prepareStatement("SELECT username FROM users WHERE id=?")){s.setLong(1,id);try(var r=s.executeQuery()){if(!r.next())throw new SQLException("User no longer exists");return r.getString(1);}}
    }
    public List<Group> groups() throws SQLException {
        List<Group> result=new ArrayList<>();try(var c=database.openConnection();var s=c.prepareStatement("SELECT g.id,g.name,(SELECT count(*) FROM group_members gm WHERE gm.group_id=g.id),(SELECT count(*) FROM messages m WHERE m.group_id=g.id) FROM study_groups g ORDER BY g.id DESC LIMIT 1000");var r=s.executeQuery()){while(r.next())result.add(new Group(r.getLong(1),r.getString(2),r.getLong(3),r.getLong(4)));}return List.copyOf(result);
    }
    /** Lock and revoke durable sessions in the same transaction. */
    public void lock(long userId,boolean locked) throws SQLException {
        try(var c=database.openConnection()){c.setAutoCommit(false);try(var s=c.prepareStatement("UPDATE users SET locked_until=?,failed_attempts=0 WHERE id=?");var revoke=c.prepareStatement("DELETE FROM sessions WHERE user_id=?")){
            s.setLong(1,locked?Long.MAX_VALUE:0);s.setLong(2,userId);if(s.executeUpdate()!=1)throw new SQLException("User no longer exists");
            if(locked){revoke.setLong(1,userId);revoke.executeUpdate();}c.commit();
        }catch(SQLException e){c.rollback();throw e;}}
    }
    /** SQLite produces a consistent snapshot, including WAL, while the server is running. */
    public void backup(Path destination) throws SQLException {
        try(var c=database.openConnection();var s=c.prepareStatement("VACUUM INTO ?")){s.setString(1,destination.toAbsolutePath().toString());s.execute();}
    }
}
