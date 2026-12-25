package com.railway.integration;

import com.railway.ServiceRegistry;
import com.railway.config.AppConfig;
import com.railway.db.ConnectionProvider;
import com.railway.db.DriverManagerConnectionProvider;
import com.railway.db.TransactionManager;
import com.railway.model.BookingRequest;
import com.railway.model.TravellerDetails;
import com.railway.model.UserSession;
import com.railway.model.enums.Gender;
import com.railway.model.enums.Role;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Creates an isolated train (own stations, route, class, seats and run) plus test
 * users in the configured database, and deletes everything it created on close.
 * Tests are skipped when no database is configured or reachable.
 */
final class TestRailwayFixture implements AutoCloseable {

    private static final int KM_BETWEEN_STOPS = 100;

    private final ConnectionProvider connectionProvider;
    private final ServiceRegistry services;
    private final Random random = new Random();
    private final List<Integer> trainIds = new ArrayList<>();
    private final List<Integer> stationIds = new ArrayList<>();
    private final List<Integer> userIds = new ArrayList<>();

    /** A run created for a test: stops are numbered 1..n in {@code stationIds} order. */
    record TestRun(int scheduleId, int travelClassId, List<Integer> stationIds) {

        BookingRequest request(UserSession user, int fromStop, int toStop, int travellers) {
            List<TravellerDetails> details = new ArrayList<>();
            for (int i = 1; i <= travellers; i++) {
                details.add(new TravellerDetails("Traveller " + user.loginId().substring(2, 8) + " " + (char) ('A' + i), 30, Gender.F));
            }
            return new BookingRequest(user.userId(), scheduleId, travelClassId,
                    stationIds.get(fromStop - 1), stationIds.get(toStop - 1), details);
        }
    }

    private TestRailwayFixture(ConnectionProvider connectionProvider, AppConfig config) {
        this.connectionProvider = connectionProvider;
        this.services = ServiceRegistry.create(config, new TransactionManager(connectionProvider), Clock.systemDefaultZone());
    }

    static Optional<TestRailwayFixture> connectIfConfigured() {
        try {
            AppConfig config = AppConfig.load();
            ConnectionProvider provider = new DriverManagerConnectionProvider(config);
            provider.openConnection().close();
            return Optional.of(new TestRailwayFixture(provider, config));
        } catch (RuntimeException | SQLException e) {
            return Optional.empty();
        }
    }

    ServiceRegistry services() {
        return services;
    }

    /** A run departing its origin tomorrow at 10:00, one hour between stops. */
    TestRun createRun(int stopCount, int seatCount, int waitlistLimit) throws SQLException {
        try (Connection connection = connectionProvider.openConnection()) {
            int trainId = insertTrain(connection);
            List<Integer> stops = new ArrayList<>();
            for (int stop = 1; stop <= stopCount; stop++) {
                int stationId = insertStation(connection);
                stops.add(stationId);
                insertRouteStop(connection, trainId, stationId, stop, stopCount);
            }
            int travelClassId = insertClassWithSeats(connection, trainId, seatCount, waitlistLimit);
            int scheduleId = insertKey(connection, "INSERT INTO TrainSchedules (TrainId, OriginDepartureDate) VALUES (?, ?)",
                    trainId, Date.valueOf(LocalDate.now().plusDays(1)));
            return new TestRun(scheduleId, travelClassId, stops);
        }
    }

    UserSession createPassenger() throws SQLException {
        String loginId = "it" + randomLetters(10);
        try (Connection connection = connectionProvider.openConnection()) {
            int userId = insertKey(connection, "INSERT INTO Users (LoginId, PasswordHash, Salt, Role) VALUES (?, 'x', 'x', 'PASSENGER')",
                    loginId);
            userIds.add(userId);
            return new UserSession(userId, loginId, Role.PASSENGER);
        }
    }

    int countRows(String sql, int id) throws SQLException {
        try (Connection connection = connectionProvider.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    @Override
    public void close() throws SQLException {
        try (Connection connection = connectionProvider.openConnection()) {
            deleteCreatedRows(connection);
        }
    }

    private int insertTrain(Connection connection) throws SQLException {
        String number = "9" + String.format("%04d", random.nextInt(10_000));
        int trainId = insertKey(connection, "INSERT INTO Trains (TrainNumber, TrainName, TrainType) VALUES (?, ?, 'EXPRESS')",
                number, "Integration Test " + number);
        trainIds.add(trainId);
        return trainId;
    }

    private int insertStation(Connection connection) throws SQLException {
        String code = "ZT" + randomLetters(6);
        int stationId = insertKey(connection,
                "INSERT INTO Stations (StationCode, StationName, City, State) VALUES (?, ?, 'Test City', 'Test State')",
                code, "Test Station " + code);
        stationIds.add(stationId);
        return stationId;
    }

    private void insertRouteStop(Connection connection, int trainId, int stationId, int stop, int stopCount)
            throws SQLException {
        String sql = """
                INSERT INTO TrainRoutes (TrainId, StationId, StopSequence, DistanceFromOriginKm,
                                         ArrivalTime, DepartureTime, DayOffset)
                VALUES (?, ?, ?, ?, ?, ?, 0)""";
        LocalTime arrival = LocalTime.of(9 + stop, 0);
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, trainId);
            ps.setInt(2, stationId);
            ps.setInt(3, stop);
            ps.setInt(4, (stop - 1) * KM_BETWEEN_STOPS);
            setTimeOrNull(ps, 5, stop == 1 ? Optional.empty() : Optional.of(arrival));
            setTimeOrNull(ps, 6, stop == stopCount ? Optional.empty() : Optional.of(arrival.plusMinutes(5)));
            ps.executeUpdate();
        }
    }

    private void setTimeOrNull(PreparedStatement ps, int index, Optional<LocalTime> time) throws SQLException {
        if (time.isPresent()) {
            ps.setTime(index, Time.valueOf(time.get()));
        } else {
            ps.setNull(index, Types.TIME);
        }
    }

    private int insertClassWithSeats(Connection connection, int trainId, int seatCount, int waitlistLimit)
            throws SQLException {
        int travelClassId = insertKey(connection,
                "INSERT INTO TravelClasses (TrainId, ClassCode, WaitlistLimit) VALUES (?, 'SL', ?)", trainId, waitlistLimit);
        for (int seat = 1; seat <= seatCount; seat++) {
            insertKey(connection, "INSERT INTO Seats (TravelClassId, CoachNumber, SeatNumber, BerthType) VALUES (?, 'S1', ?, 'LOWER')",
                    travelClassId, seat);
        }
        return travelClassId;
    }

    private void deleteCreatedRows(Connection connection) throws SQLException {
        if (!trainIds.isEmpty()) {
            String trains = idList(trainIds);
            String schedules = "SELECT ScheduleId FROM TrainSchedules WHERE TrainId IN " + trains;
            String bookings = "SELECT BookingId FROM Bookings WHERE ScheduleId IN (" + schedules + ")";
            execute(connection, "DELETE FROM SeatReservations WHERE ScheduleId IN (" + schedules + ")");
            execute(connection, "DELETE FROM PaymentTransactions WHERE BookingId IN (" + bookings + ")");
            execute(connection, "DELETE FROM BookingPassengers WHERE BookingId IN (" + bookings + ")");
            execute(connection, "DELETE FROM Bookings WHERE ScheduleId IN (" + schedules + ")");
            execute(connection, "DELETE FROM AuditLogs WHERE EntityName = 'TrainSchedule' AND EntityId IN "
                    + "(SELECT CAST(ScheduleId AS VARCHAR(20)) FROM TrainSchedules WHERE TrainId IN " + trains + ")");
            execute(connection, "DELETE FROM TrainSchedules WHERE TrainId IN " + trains);
            execute(connection, "DELETE FROM Seats WHERE TravelClassId IN (SELECT TravelClassId FROM TravelClasses WHERE TrainId IN " + trains + ")");
            execute(connection, "DELETE FROM TravelClasses WHERE TrainId IN " + trains);
            execute(connection, "DELETE FROM TrainRoutes WHERE TrainId IN " + trains);
            execute(connection, "DELETE FROM Trains WHERE TrainId IN " + trains);
        }
        if (!stationIds.isEmpty()) {
            execute(connection, "DELETE FROM Stations WHERE StationId IN " + idList(stationIds));
        }
        if (!userIds.isEmpty()) {
            execute(connection, "DELETE FROM AuditLogs WHERE UserId IN " + idList(userIds));
            execute(connection, "DELETE FROM Users WHERE UserId IN " + idList(userIds));
        }
    }

    private int insertKey(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private String idList(List<Integer> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(", ", "(", ")"));
    }

    private String randomLetters(int length) {
        StringBuilder letters = new StringBuilder();
        for (int i = 0; i < length; i++) {
            letters.append((char) ('A' + random.nextInt(26)));
        }
        return letters.toString();
    }
}
