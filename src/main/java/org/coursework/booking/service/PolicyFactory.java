package org.coursework.booking.service;

import org.coursework.booking.domain.Resource;

/** Simple Factory keeps selection of the Strategy outside the service. */
public final class PolicyFactory {
    private PolicyFactory() { }
    public static BookingPolicy forKind(Resource.Kind kind) {
        return switch (kind) {
            case ROOM -> new BusinessHoursPolicy(4);
            case LAB -> new BusinessHoursPolicy(2);
        };
    }
}
