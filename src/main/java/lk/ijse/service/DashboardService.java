package lk.ijse.service;

import lk.ijse.dao.DashboardDao;
import lk.ijse.model.DashboardData;
import java.sql.SQLException;

/** Main dashboard use case. */
public class DashboardService {
    private final DashboardDao dashboardDao = new DashboardDao();
    public DashboardData load() throws SQLException { return dashboardDao.load(); }
}
