package ma.smartcampus.dto;

public record DashboardResponse(
        long roomCount,
        long reservationCount,
        Long pendingCount,
        Long studentCount,
        Long professorCount
) {
}
