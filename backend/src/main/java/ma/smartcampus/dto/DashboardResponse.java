package ma.smartcampus.dto;

public record DashboardResponse(
        long roomCount,
        long reservationCount,
        Long studentCount,
        Long professorCount
) {
}
