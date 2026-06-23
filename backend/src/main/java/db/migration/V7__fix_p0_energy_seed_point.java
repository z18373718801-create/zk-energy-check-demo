package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.PreparedStatement;

public class V7__fix_p0_energy_seed_point extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "UPDATE energy_data SET measure_point_id = 13, unit = CASE WHEN unit = 'm3' THEN 'm3' ELSE 'kWh' END " +
                        "WHERE import_record_id = (SELECT id FROM import_record WHERE batch_no = 'IMP202506180003') AND measure_point_id = 14")) {
            ps.executeUpdate();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "UPDATE data_quality_issue SET measure_point_id = 13 WHERE quality_check_id IN (SELECT id FROM data_quality_check WHERE check_no IN ('DQ202506180003') OR import_record_id = (SELECT id FROM import_record WHERE batch_no = 'IMP202506180003')) AND measure_point_id = 14")) {
            ps.executeUpdate();
        }
    }
}
