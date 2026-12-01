package db.migration;

import com.studyapp.backend.repository.LegacyDataRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

public class V2__legacy_owner_and_subject_keys extends BaseJavaMigration {
    @Override
    public void migrate(Context context) {
        var dataSource = new SingleConnectionDataSource(context.getConnection(), true);
        var legacyDataRepository = new LegacyDataRepository(new JdbcTemplate(dataSource));
        legacyDataRepository.dropLegacyGlobalReviewSubjectConstraint();
        legacyDataRepository.removeUnownedRecords();

        if (legacyDataRepository.subjectKeyMigrationPending()) {
            legacyDataRepository.migrateSubjectKeys();
        }

    }
}
