package com.example.attendance.service;

import com.example.attendance.dto.EventRequestDTO;
import com.example.attendance.entity.Event;
import com.example.attendance.entity.User;
import com.example.attendance.repository.EventRepository;
import com.example.attendance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EventService {
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public Event createEvent(EventRequestDTO eventRequest, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new IllegalStateException("User not found with email: " + userEmail));

        log.info("Creating event for user ID: {} with email: {}", user.getId(), userEmail);

        Event event = new Event();
        event.setName(eventRequest.getName());
        event.setDate(eventRequest.getDate());
        event.setTime(eventRequest.getTime());
        event.setPlace(eventRequest.getPlace());
        event.setDescription(eventRequest.getDescription());
        event.setUser(user);
        event.setQrCode(generateQrCode());
        
        // Handle price information
        event.setIsFree(eventRequest.getIsFree());
        if (eventRequest.getIsFree()) {
            event.setPrice(BigDecimal.ZERO);
            log.info("Creating free event: {}", eventRequest.getName());
        } else {
            BigDecimal price = eventRequest.getPrice() != null ? eventRequest.getPrice() : BigDecimal.ZERO;
            event.setPrice(price);
            log.info("Creating paid event: {} with price: {}", eventRequest.getName(), price);
        }
        
        // Handle recurrence fields
        if (eventRequest.getRecurrencePattern() != null && !eventRequest.getRecurrencePattern().equals("none")) {
            event.setRecurrencePattern(eventRequest.getRecurrencePatternEnum());
            event.setRecurrenceInterval(eventRequest.getRecurrenceInterval() != null ? eventRequest.getRecurrenceInterval() : 1);
            event.setRecurrenceEndDate(eventRequest.getRecurrenceEndDate());
            event.setRecurrenceCount(eventRequest.getRecurrenceCount());
            event.setIsRecurringInstance(false);
        } else {
            event.setRecurrencePattern(Event.RecurrencePattern.NONE);
            event.setRecurrenceInterval(1);
            event.setIsRecurringInstance(false);
        }
        
        // Handle online/offline fields
        event.setIsOnline(eventRequest.getIsOnline());
        if (eventRequest.getIsOnline()) {
            event.setMeetingUrl(eventRequest.getMeetingUrl());
            event.setMeetingId(eventRequest.getMeetingId());
            event.setMeetingPasscode(eventRequest.getMeetingPasscode());
        }
        
        // Handle requiresApproval field
        if (eventRequest.getRequiresApproval() != null) {
            event.setRequiresApproval(eventRequest.getRequiresApproval());
        } else {
            event.setRequiresApproval(true);
        }
        
        // Set other fields
        event.setMaxCapacity(eventRequest.getMaxCapacity());
        event.setRegistrationDeadline(eventRequest.getRegistrationDeadline());
        event.setCategory(eventRequest.getCategory());
        event.setStatus(eventRequest.getStatus());
        
        // Set deleted flag to false by default
        event.setDeleted(false);
        
        Event savedEvent = eventRepository.save(event);
        log.info("Event created successfully with ID: {} for user ID: {}, Price: {}", 
                savedEvent.getId(), user.getId(), savedEvent.getPrice());
        
        return savedEvent;
    }

    public List<Event> getEventsByUserEmail(String email) {
        log.info("Fetching events for user email: {}", email);
        
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalStateException("User not found with email: " + email));
        
        log.info("Found user with ID: {} for email: {}", user.getId(), email);
        
        // Only fetch non-deleted events
        List<Event> events = eventRepository.findByUserId(user.getId());
        log.info("Found {} events for user ID: {}", events.size(), user.getId());
        
        // Log event details for debugging including price info
        events.forEach(event -> 
            log.info("Event: ID={}, name='{}', user_id={}, isFree={}, price={}, deleted={}", 
                event.getId(), event.getName(), event.getUser().getId(), 
                event.getIsFree(), event.getPrice(), event.getDeleted())
        );
        
        return events;
    }

    public Event getEventById(Long id) {
        Event event = eventRepository.findById(id)
            .orElseThrow(() -> new IllegalStateException("Event not found with ID: " + id));
        
        // Check if event is soft-deleted
        if (event.getDeleted() != null && event.getDeleted()) {
            throw new IllegalStateException("Event with ID: " + id + " has been deleted");
        }
        
        return event;
    }

    public Event verifyEventQrCode(Long eventId, String qrCode) {
        Event event = eventRepository.findById(eventId)
            .orElseThrow(() -> new IllegalStateException("Event not found with ID: " + eventId));

        // Check if event is soft-deleted
        if (event.getDeleted() != null && event.getDeleted()) {
            throw new IllegalStateException("Event with ID: " + eventId + " has been deleted");
        }

        if (!qrCode.equals(event.getQrCode())) {
            throw new IllegalStateException("Invalid QR code for event ID: " + eventId);
        }
        return event;
    }

    public void deleteEvent(Long id, boolean permanent) {
        Event event = eventRepository.findById(id)
            .orElseThrow(() -> new IllegalStateException("Event not found with ID: " + id));

        if (permanent) {
            // Permanent delete from database
            eventRepository.deleteById(id);
            log.info("Permanently deleted event with ID: {}", id);
        } else {
            // Soft delete (set deleted flag)
            event.setDeleted(true);
            eventRepository.save(event);
            log.info("Soft deleted event with ID: {}", id);
        }
    }

    // Helper method to get events by user ID directly (useful for debugging)
    public List<Event> getEventsByUserId(Long userId) {
        return eventRepository.findByUserId(userId);
    }
    
    // Get events including deleted ones (for admin purposes)
    public List<Event> getEventsByUserEmailIncludingDeleted(String email) {
        log.info("Fetching events (including deleted) for user email: {}", email);
        
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalStateException("User not found with email: " + email));
        
        // Use a custom repository method to include deleted events
        List<Event> events = eventRepository.findByUserIdIncludingDeleted(user.getId());
        log.info("Found {} events (including deleted) for user ID: {}", events.size(), user.getId());
        
        return events;
    }
    
    // Restore a soft-deleted event
    public void restoreEvent(Long id) {
        Event event = eventRepository.findById(id)
            .orElseThrow(() -> new IllegalStateException("Event not found with ID: " + id));
        
        if (event.getDeleted() == null || !event.getDeleted()) {
            log.warn("Event with ID: {} is not deleted, cannot restore", id);
            return;
        }
        
        event.setDeleted(false);
        eventRepository.save(event);
        log.info("Restored event with ID: {}", id);
    }
    
    // Price-related service methods
    public List<Event> getFreeEvents() {
        log.info("Fetching all free events");
        return eventRepository.findByIsFree(true);
    }
    
    public List<Event> getPaidEvents() {
        log.info("Fetching all paid events");
        return eventRepository.findByIsFree(false);
    }
    
    public List<Event> getFreeEventsByUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new IllegalStateException("User not found with email: " + userEmail));
        log.info("Fetching free events for user: {}", userEmail);
        return eventRepository.findFreeEventsByUserId(user.getId());
    }
    
    public List<Event> getPaidEventsByUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new IllegalStateException("User not found with email: " + userEmail));
        log.info("Fetching paid events for user: {}", userEmail);
        return eventRepository.findPaidEventsByUserId(user.getId());
    }
    
    public List<Event> getEventsByPriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        log.info("Fetching events with price between {} and {}", minPrice, maxPrice);
        return eventRepository.findByPriceBetween(minPrice, maxPrice);
    }
    
    public BigDecimal getAveragePriceOfPaidEvents() {
        BigDecimal avgPrice = eventRepository.getAveragePriceOfPaidEvents();
        log.info("Average price of paid events: {}", avgPrice);
        return avgPrice != null ? avgPrice : BigDecimal.ZERO;
    }
    
    public Long countFreeEvents() {
        return eventRepository.countByIsFree(true);
    }
    
    public Long countPaidEvents() {
        return eventRepository.countByIsFree(false);
    }

    private String generateQrCode() {
        return "EVT-" + UUID.randomUUID().toString();
    }
}