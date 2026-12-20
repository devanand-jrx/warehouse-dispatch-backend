package in.tdb.warehouse.report;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ShipmentReportController {

    private final ShipmentReportService reportService;

    public ShipmentReportController(ShipmentReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/shipments")
    public ShipmentReport shipments(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.forDate(date);
    }
}
