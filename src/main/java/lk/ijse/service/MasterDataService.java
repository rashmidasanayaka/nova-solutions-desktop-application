package lk.ijse.service;

import lk.ijse.dao.MasterDataDao;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterDataType;
import lk.ijse.model.MasterRecord;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** Shop-record use cases used by the screens. SQL stays inside MasterDataDao. */
public class MasterDataService {
    private final MasterDataDao recordDao = new MasterDataDao();

    public List<MasterRecord> search(MasterDataType type, String searchText) throws SQLException {
        return recordDao.search(type, searchText);
    }

    public List<MasterDataStat> getStats(MasterDataType type) throws SQLException {
        return recordDao.getStats(type);
    }

    public List<LookupOption> getCategories() throws SQLException {
        return recordDao.getCategories();
    }

    public void create(MasterDataType type, Map<String, String> values) throws SQLException {
        recordDao.save(type, null, values);
    }

    public void update(MasterDataType type, int id, Map<String, String> values) throws SQLException {
        recordDao.save(type, id, values);
    }

    public void remove(MasterDataType type, int id) throws SQLException {
        recordDao.remove(type, id);
    }
}
