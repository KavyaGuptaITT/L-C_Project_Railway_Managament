package com.railway.service;

import com.railway.config.AppConfig;
import com.railway.dao.FareRuleDao;
import com.railway.dao.TrainSearchDao;
import com.railway.db.TransactionManager;
import com.railway.exception.ValidationException;
import com.railway.model.ClassAvailability;
import com.railway.model.ClassSeatCount;
import com.railway.model.FareRule;
import com.railway.model.Station;
import com.railway.model.TrainSearchResult;
import com.railway.service.validation.InputValidator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Route-based train search and segment-wise seat availability. */
public class TrainSearchService {

    private final TransactionManager transactionManager;
    private final TrainSearchDao trainSearchDao;
    private final FareRuleDao fareRuleDao;
    private final ReferenceDataLookup lookup;
    private final FareCalculator fareCalculator;
    private final AppConfig config;
    private final Clock clock;

    public TrainSearchService(TransactionManager transactionManager, TrainSearchDao trainSearchDao,
                              FareRuleDao fareRuleDao, ReferenceDataLookup lookup, FareCalculator fareCalculator,
                              AppConfig config, Clock clock) {
        this.transactionManager = transactionManager;
        this.trainSearchDao = trainSearchDao;
        this.fareRuleDao = fareRuleDao;
        this.lookup = lookup;
        this.fareCalculator = fareCalculator;
        this.config = config;
        this.clock = clock;
    }

    /**
     * Trains that leave {@code sourceCode} on {@code journeyDate} and later reach
     * {@code destinationCode}. Runs that have already left the source are excluded.
     */
    public List<TrainSearchResult> search(String sourceCode, String destinationCode, LocalDate journeyDate) {
        String source = InputValidator.stationCode(sourceCode);
        String destination = InputValidator.stationCode(destinationCode);
        validateSearch(source, destination, journeyDate);
        LocalDateTime now = LocalDateTime.now(clock);
        return transactionManager.withConnection(connection -> {
            Station from = lookup.requireActiveStation(connection, source);
            Station to = lookup.requireActiveStation(connection, destination);
            return trainSearchDao.search(connection, from.stationId(), to.stationId(), journeyDate).stream()
                    .filter(result -> result.departure().isAfter(now))
                    .toList();
        });
    }

    public List<ClassAvailability> availability(TrainSearchResult train) {
        return transactionManager.withConnection(connection -> {
            Map<String, FareRule> fareRules = fareRuleDao.findAll(connection).stream()
                    .collect(Collectors.toMap(FareRule::classCode, Function.identity()));
            return trainSearchDao.countSeatsByClass(connection, train.scheduleId(), train.trainId(), train.segment())
                    .stream()
                    .filter(count -> fareRules.containsKey(count.classCode()))
                    .map(count -> toAvailability(count, fareRules.get(count.classCode()), train.distanceKm()))
                    .toList();
        });
    }

    private void validateSearch(String source, String destination, LocalDate journeyDate) {
        if (source.equals(destination)) {
            throw new ValidationException("Source and destination must be different stations.");
        }
        LocalDate today = LocalDate.now(clock);
        if (journeyDate.isBefore(today)) {
            throw new ValidationException("The journey date cannot be in the past.");
        }
        if (journeyDate.isAfter(today.plusDays(config.getBookingAdvanceDays()))) {
            throw new ValidationException("Bookings open only " + config.getBookingAdvanceDays()
                    + " days before the journey.");
        }
    }

    private ClassAvailability toAvailability(ClassSeatCount count, FareRule rule, int distanceKm) {
        return new ClassAvailability(count.travelClassId(), count.classCode(), count.className(),
                count.totalSeats(), count.freeSeats(), count.waitlistCount(), count.waitlistLimit(),
                fareCalculator.calculate(rule, distanceKm));
    }
}
