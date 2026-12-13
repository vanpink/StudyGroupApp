package vn.edu.studygroup.server.repository.impl;

import vn.edu.studygroup.common.dto.DuelData.*;
import vn.edu.studygroup.server.repository.Database;
import vn.edu.studygroup.server.repository.DuelRepository;
import java.sql.*;
import java.util.*;

/** JDBC implementation for Duel. All SQL is parameterized and scoped to one transaction. */
public final class JdbcDuelRepository implements DuelRepository {
    private final Database database;
    public JdbcDuelRepository(Database database) { this.database = Objects.requireNonNull(database); }

    @Override public <T> T transaction(Work<T> work) throws Exception {
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                T value = work.run(new Tx(connection)); connection.commit(); return value;
            } catch (Exception | Error failure) {
                try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
    }

    /** Installs the built-in public catalog once; used before exposing public bank results. */
    public int seedPublicBank() throws SQLException {
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                int inserted = DuelSeedMigration.apply(connection);
                connection.commit();
                return inserted;
            } catch (SQLException | RuntimeException failure) {
                try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
    }

    public static final class Tx {
        private final Connection connection;
        Tx(Connection connection) { this.connection = connection; }

        public GroupAccess group(long groupId, long userId) throws SQLException {
            try (PreparedStatement ps = connection.prepareStatement("SELECT gm.role,g.is_archived FROM group_members gm JOIN study_groups g ON g.id=gm.group_id WHERE gm.group_id=? AND gm.user_id=?")) {
                ps.setLong(1, groupId); ps.setLong(2, userId);
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? new GroupAccess(rs.getString(1), rs.getInt(2) != 0) : null; }
            }
        }
        public record GroupAccess(String role, boolean archived) { }

        public List<QuizSummary> quizzes(QuizQuery query, long userId) throws SQLException {
            String sql = "SELECT q.*,u.full_name,(SELECT COUNT(*) FROM quiz_questions x WHERE x.quiz_id=q.id) question_count FROM quiz_sets q JOIN users u ON u.id=q.owner_id WHERE ((q.scope='PUBLIC_BANK') OR (q.scope='GROUP_BANK' AND q.group_id=?)) AND (? IS NULL OR q.scope=?) AND (? IS NULL OR lower(q.subject)=lower(?)) AND (?='' OR lower(q.title) LIKE ? ESCAPE '\\' OR lower(q.description) LIKE ? ESCAPE '\\') AND q.id<? ORDER BY q.id DESC LIMIT ?";
            String keyword = escapeLike(query.keyword() == null ? "" : query.keyword().strip().toLowerCase(Locale.ROOT));
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                nullableLong(ps,1,query.groupId()); ps.setString(2,query.scope()); ps.setString(3,query.scope());
                ps.setString(4,query.subject()); ps.setString(5,query.subject()); ps.setString(6,keyword);
                ps.setString(7,"%"+keyword+"%"); ps.setString(8,"%"+keyword+"%");
                ps.setLong(9, query.beforeId() == 0 ? Long.MAX_VALUE : query.beforeId()); ps.setInt(10,query.limit()+1);
                try (ResultSet rs=ps.executeQuery()) { List<QuizSummary> rows=new ArrayList<>(); while(rs.next())rows.add(summary(rs)); return rows; }
            }
        }
        public QuizSummary quiz(long id) throws SQLException {
            try (PreparedStatement ps=connection.prepareStatement("SELECT q.*,u.full_name,(SELECT COUNT(*) FROM quiz_questions x WHERE x.quiz_id=q.id) question_count FROM quiz_sets q JOIN users u ON u.id=q.owner_id WHERE q.id=?")) {
                ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?summary(rs):null;}
            }
        }
        public boolean quizUsed(long quizId) throws SQLException {try(PreparedStatement ps=connection.prepareStatement("SELECT 1 FROM duel_rooms WHERE quiz_id=? LIMIT 1")){ps.setLong(1,quizId);try(ResultSet rs=ps.executeQuery()){return rs.next();}}}
        public QuizDetail detail(long id) throws SQLException {
            QuizSummary quiz=quiz(id); if(quiz==null)return null;
            List<QuizQuestion> questions=new ArrayList<>();
            try(PreparedStatement q=connection.prepareStatement("SELECT id,position,prompt FROM quiz_questions WHERE quiz_id=? ORDER BY position")){
                q.setLong(1,id);try(ResultSet rows=q.executeQuery()){
                    while(rows.next()){
                        long questionId=rows.getLong(1);Map<String,String> options=new LinkedHashMap<>();
                        try(PreparedStatement o=connection.prepareStatement("SELECT option_key,option_text FROM quiz_options WHERE question_id=? ORDER BY option_key")){
                            o.setLong(1,questionId);try(ResultSet values=o.executeQuery()){while(values.next())options.put(values.getString(1),values.getString(2));}
                        }
                        questions.add(new QuizQuestion(questionId,rows.getInt(2),rows.getString(3),Map.copyOf(options)));
                    }
                }
            }
            return new QuizDetail(quiz,List.copyOf(questions));
        }
        public QuizSummary saveQuiz(long ownerId, QuizSave value, long now) throws SQLException {
            long quizId=value.id();
            if(quizId==0){
                try(PreparedStatement ps=connection.prepareStatement("INSERT INTO quiz_sets(owner_id,group_id,scope,subject,title,description,created_at) VALUES(?,?,?,?,?,?,?)")){
                    ps.setLong(1,ownerId);nullableLong(ps,2,value.groupId());ps.setString(3,value.scope());ps.setString(4,value.subject());ps.setString(5,value.title());ps.setString(6,value.description());ps.setLong(7,now);ps.executeUpdate();
                }
                try(Statement s=connection.createStatement();ResultSet rs=s.executeQuery("SELECT last_insert_rowid()")){rs.next();quizId=rs.getLong(1);}
            }else{
                try(PreparedStatement ps=connection.prepareStatement("UPDATE quiz_sets SET group_id=?,scope=?,subject=?,title=?,description=? WHERE id=? AND owner_id=?")){
                    nullableLong(ps,1,value.groupId());ps.setString(2,value.scope());ps.setString(3,value.subject());ps.setString(4,value.title());ps.setString(5,value.description());ps.setLong(6,quizId);ps.setLong(7,ownerId);if(ps.executeUpdate()!=1)throw new SQLException("Quiz update did not affect one row");
                }
                try(PreparedStatement ps=connection.prepareStatement("DELETE FROM quiz_questions WHERE quiz_id=?")){ps.setLong(1,quizId);ps.executeUpdate();}
            }
            for(int index=0;index<value.questions().size();index++){
                QuestionInput question=value.questions().get(index);long questionId;
                try(PreparedStatement ps=connection.prepareStatement("INSERT INTO quiz_questions(quiz_id,position,prompt) VALUES(?,?,?)")){
                    ps.setLong(1,quizId);ps.setInt(2,index);ps.setString(3,question.prompt());ps.executeUpdate();
                }
                try(Statement s=connection.createStatement();ResultSet rs=s.executeQuery("SELECT last_insert_rowid()")){rs.next();questionId=rs.getLong(1);}
                try(PreparedStatement ps=connection.prepareStatement("INSERT INTO quiz_options(question_id,option_key,option_text,is_correct) VALUES(?,?,?,?)")){
                    for(String key:List.of("A","B","C","D")){ps.setLong(1,questionId);ps.setString(2,key);ps.setString(3,question.options().get(key));ps.setInt(4,question.correctOptions().contains(key)?1:0);ps.addBatch();}ps.executeBatch();
                }
            }
            return quiz(quizId);
        }
        public boolean deleteQuiz(long id,long owner) throws SQLException {
            try(PreparedStatement ps=connection.prepareStatement("DELETE FROM quiz_sets WHERE id=? AND owner_id=?")){ps.setLong(1,id);ps.setLong(2,owner);return ps.executeUpdate()==1;}
        }
        public long createRoom(String code,RoomCreate q,long creator,long now) throws SQLException {
            try(PreparedStatement ps=connection.prepareStatement("INSERT INTO duel_rooms(room_code,group_id,quiz_id,creator_id,status,question_seconds,created_at) VALUES(?,?,?,?,'WAITING',?,?)")){
                ps.setString(1,code);ps.setLong(2,q.groupId());ps.setLong(3,q.quizId());ps.setLong(4,creator);ps.setInt(5,q.questionSeconds());ps.setLong(6,now);ps.executeUpdate();
            }
            try(Statement s=connection.createStatement();ResultSet rs=s.executeQuery("SELECT last_insert_rowid()")){rs.next();long id=rs.getLong(1);join(id,creator,now);return id;}
        }
        public DuelRoom room(long id) throws SQLException {
            try(PreparedStatement ps=connection.prepareStatement("SELECT r.*,q.title,(SELECT COUNT(*) FROM quiz_questions WHERE quiz_id=q.id) question_count FROM duel_rooms r JOIN quiz_sets q ON q.id=r.quiz_id WHERE r.id=?")){
                ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())return null;List<DuelParticipant> participants=participants(id);long start=rs.getLong("started_at");Long started=rs.wasNull()?null:start;return new DuelRoom(id,rs.getString("room_code"),rs.getLong("group_id"),rs.getLong("quiz_id"),rs.getString("title"),rs.getString("status"),rs.getLong("creator_id"),rs.getInt("question_seconds"),rs.getInt("question_count"),rs.getLong("created_at"),started,participants);}
            }
        }
        public DuelRoom roomByCode(String code,long groupId) throws SQLException {
            try(PreparedStatement ps=connection.prepareStatement("SELECT id FROM duel_rooms WHERE room_code=? AND group_id=?")){ps.setString(1,code);ps.setLong(2,groupId);try(ResultSet rs=ps.executeQuery()){return rs.next()?room(rs.getLong(1)):null;}}
        }
        private List<DuelParticipant> participants(long roomId) throws SQLException {
            try(PreparedStatement ps=connection.prepareStatement("SELECT p.user_id,u.full_name,p.score,p.correct_count,p.answered_count,p.finished_at FROM duel_participants p JOIN users u ON u.id=p.user_id WHERE p.room_id=? ORDER BY p.score DESC,p.joined_at,p.user_id")){
                ps.setLong(1,roomId);try(ResultSet rs=ps.executeQuery()){List<DuelParticipant> rows=new ArrayList<>();while(rs.next()){long finish=rs.getLong(6);Long finished=rs.wasNull()?null:finish;rows.add(new DuelParticipant(rs.getLong(1),rs.getString(2),rs.getInt(3),rs.getInt(4),rs.getInt(5),finished));}return List.copyOf(rows);}
            }
        }
        public boolean isParticipant(long roomId,long userId)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("SELECT 1 FROM duel_participants WHERE room_id=? AND user_id=?")){ps.setLong(1,roomId);ps.setLong(2,userId);try(ResultSet rs=ps.executeQuery()){return rs.next();}}}
        public void join(long roomId,long userId,long now)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("INSERT OR IGNORE INTO duel_participants(room_id,user_id,joined_at) VALUES(?,?,?)")){ps.setLong(1,roomId);ps.setLong(2,userId);ps.setLong(3,now);ps.executeUpdate();}}
        public void startRoom(long roomId,long now)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("UPDATE duel_rooms SET status='RUNNING',started_at=? WHERE id=? AND status='WAITING'")){ps.setLong(1,now);ps.setLong(2,roomId);ps.executeUpdate();}}
        public QuizQuestion question(long quizId,int index)throws SQLException{
            try(PreparedStatement ps=connection.prepareStatement("SELECT id,prompt FROM quiz_questions WHERE quiz_id=? AND position=?")){ps.setLong(1,quizId);ps.setInt(2,index);try(ResultSet rs=ps.executeQuery()){if(!rs.next())return null;long id=rs.getLong(1);Map<String,String> options=new LinkedHashMap<>();try(PreparedStatement q=connection.prepareStatement("SELECT option_key,option_text FROM quiz_options WHERE question_id=? ORDER BY option_key")){q.setLong(1,id);try(ResultSet opts=q.executeQuery()){while(opts.next())options.put(opts.getString(1),opts.getString(2));}}return new QuizQuestion(id,index,rs.getString(2),Map.copyOf(options));}}
        }
        public Set<String> correctOptions(long questionId)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("SELECT option_key FROM quiz_options WHERE question_id=? AND is_correct=1 ORDER BY option_key")){ps.setLong(1,questionId);try(ResultSet rs=ps.executeQuery()){Set<String> keys=new TreeSet<>();while(rs.next())keys.add(rs.getString(1));return Set.copyOf(keys);}}}
        public boolean hasAnswer(long roomId,long userId,long questionId)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("SELECT 1 FROM duel_answers WHERE room_id=? AND user_id=? AND question_id=?")){ps.setLong(1,roomId);ps.setLong(2,userId);ps.setLong(3,questionId);try(ResultSet rs=ps.executeQuery()){return rs.next();}}}
        public void saveAnswer(long roomId,long userId,long questionId,Set<String> selected,boolean correct,long responseMs,int points)throws SQLException{
            String encoded=String.join(",",new TreeSet<>(selected));
            try(PreparedStatement ps=connection.prepareStatement("INSERT INTO duel_answers(room_id,user_id,question_id,selected_options,is_correct,response_ms,points) VALUES(?,?,?,?,?,?,?)")){ps.setLong(1,roomId);ps.setLong(2,userId);ps.setLong(3,questionId);ps.setString(4,encoded);ps.setInt(5,correct?1:0);ps.setLong(6,responseMs);ps.setInt(7,points);ps.executeUpdate();}
            try(PreparedStatement ps=connection.prepareStatement("UPDATE duel_participants SET score=score+?,correct_count=correct_count+?,answered_count=answered_count+1 WHERE room_id=? AND user_id=?")){ps.setInt(1,points);ps.setInt(2,correct?1:0);ps.setLong(3,roomId);ps.setLong(4,userId);ps.executeUpdate();}
        }
        public void finishParticipant(long roomId,long userId,long now)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("UPDATE duel_participants SET finished_at=COALESCE(finished_at,?) WHERE room_id=? AND user_id=?")){ps.setLong(1,now);ps.setLong(2,roomId);ps.setLong(3,userId);ps.executeUpdate();}}
        public void finishRoom(long roomId,long now)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("UPDATE duel_rooms SET status='FINISHED',finished_at=COALESCE(finished_at,?) WHERE id=? AND status='RUNNING'")){ps.setLong(1,now);ps.setLong(2,roomId);ps.executeUpdate();}try(PreparedStatement ps=connection.prepareStatement("UPDATE duel_participants SET finished_at=COALESCE(finished_at,?) WHERE room_id=?")){ps.setLong(1,now);ps.setLong(2,roomId);ps.executeUpdate();}}
        public boolean allFinished(long roomId)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("SELECT COUNT(*),SUM(CASE WHEN finished_at IS NULL THEN 1 ELSE 0 END) FROM duel_participants WHERE room_id=?")){ps.setLong(1,roomId);try(ResultSet rs=ps.executeQuery()){return rs.next()&&rs.getInt(1)>0&&rs.getInt(2)==0;}}}
        public Set<Long> memberIds(long groupId)throws SQLException{try(PreparedStatement ps=connection.prepareStatement("SELECT user_id FROM group_members WHERE group_id=?")){ps.setLong(1,groupId);try(ResultSet rs=ps.executeQuery()){Set<Long> ids=new HashSet<>();while(rs.next())ids.add(rs.getLong(1));return Set.copyOf(ids);}}}
        public Leaderboard leaderboard(long groupId,int limit)throws SQLException{
            String sql="WITH finished AS (SELECT p.*,r.group_id,MAX(p.score) OVER(PARTITION BY p.room_id) top_score FROM duel_participants p JOIN duel_rooms r ON r.id=p.room_id WHERE r.group_id=? AND r.status='FINISHED') SELECT f.user_id,u.full_name,SUM(f.score) score,SUM(f.correct_count) correct,SUM(f.answered_count) answered,COUNT(*) matches,SUM(CASE WHEN f.score=f.top_score THEN 1 ELSE 0 END) wins FROM finished f JOIN users u ON u.id=f.user_id GROUP BY f.user_id,u.full_name ORDER BY score DESC,correct DESC,matches DESC,u.full_name COLLATE NOCASE LIMIT ?";
            try(PreparedStatement ps=connection.prepareStatement(sql)){ps.setLong(1,groupId);ps.setInt(2,limit);try(ResultSet rs=ps.executeQuery()){List<LeaderboardEntry> rows=new ArrayList<>();int rank=1;while(rs.next()){int answered=rs.getInt("answered"),correct=rs.getInt("correct");int accuracy=answered==0?0:Math.round(correct*100f/answered);rows.add(new LeaderboardEntry(rank++,rs.getLong("user_id"),rs.getString("full_name"),rs.getInt("score"),correct,answered,rs.getInt("matches"),rs.getInt("wins"),accuracy));}return new Leaderboard(groupId,List.copyOf(rows));}}
        }
        private static QuizSummary summary(ResultSet rs)throws SQLException{long group=rs.getLong("group_id");Long groupId=rs.wasNull()?null:group;return new QuizSummary(rs.getLong("id"),groupId,rs.getLong("owner_id"),rs.getString("full_name"),rs.getString("scope"),rs.getString("subject"),rs.getString("title"),rs.getString("description"),rs.getInt("question_count"),rs.getLong("created_at"));}
        private static void nullableLong(PreparedStatement ps,int index,Long value)throws SQLException{if(value==null)ps.setNull(index,Types.BIGINT);else ps.setLong(index,value);}
        private static String escapeLike(String text){return text.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");}
        public Set<Long> multipleIds(long quiz) throws SQLException {
            try (var ps = connection.prepareStatement("""
                    SELECT o.question_id FROM quiz_options o JOIN quiz_questions q ON q.id=o.question_id
                    WHERE q.quiz_id=? AND o.is_correct=1 GROUP BY o.question_id HAVING COUNT(*)>1""")) {
                ps.setLong(1,quiz);
                var ids = new HashSet<Long>();
                try (var rows=ps.executeQuery()) { while (rows.next()) ids.add(rows.getLong(1)); }
                return Set.copyOf(ids);
            }
        }
        public Map<Long,Set<String>> playerAnswers(long room,long user) throws SQLException {
            try (var ps=connection.prepareStatement("SELECT question_id,selected_options FROM duel_answers WHERE room_id=? AND user_id=?")) {
                ps.setLong(1,room);
                ps.setLong(2,user);
                var result=new HashMap<Long,Set<String>>();
                try(var rows=ps.executeQuery()) {
                    while(rows.next()) result.put(rows.getLong(1),Set.of(rows.getString(2).split(",")));
                }
                return result;
            }
        }
    }
}
