package lk.ijse.service;

import lk.ijse.dao.InvoiceDao;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import java.sql.SQLException;
import java.util.List;

/** Invoice browse use cases. New invoices are created with sales. */
public class InvoiceService {
    private final InvoiceDao invoiceDao = new InvoiceDao();
    public List<MasterRecord> search(String text) throws SQLException { return invoiceDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return invoiceDao.getStats(); }
}
