package db.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.util.Map;
import java.util.UUID;

public class V5__publish_existing_flashcards extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        var mapper = new ObjectMapper();

        try (var cards = connection.prepareStatement("SELECT user_id, id, subject, question, answer FROM flashcards");
             var rows = cards.executeQuery();
             var version = connection.prepareStatement("""
                     INSERT INTO sync_entity_versions (user_id, entity_type, entity_id, version, deleted)
                     VALUES (?, 'FLASHCARD', ?, 1, false)
                     """);
             var event = connection.prepareStatement("""
                     INSERT INTO sync_change_log (user_id, entity_type, entity_id, version, operation, change_id, payload)
                     VALUES (?, 'FLASHCARD', ?, 1, 'UPSERT', ?, ?)
                     """)) {

            while (rows.next()) {
                String owner = rows.getString("user_id");
                String id = rows.getString("id");
                version.setString(1, owner);
                version.setString(2, id);
                version.executeUpdate();
                event.setString(1, owner);
                event.setString(2, id);
                event.setString(3, UUID.randomUUID().toString());
                event.setString(4, mapper.writeValueAsString(Map.of("subject", rows.getString("subject"),
                        "question", rows.getString("question"), "answer", rows.getString("answer"))));
                event.executeUpdate();
            }

        }
    }
}
