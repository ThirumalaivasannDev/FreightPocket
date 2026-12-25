package com.shipshare.specification;

import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.Role;
import com.shipshare.repository.ContainerRepository;
import com.shipshare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
// Matches DataModelSmokeTest: runs against PostgreSQL and rolls back after each test.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ContainerSpecificationsTest {

    @Autowired
    private ContainerRepository containerRepository;

    @Autowired
    private UserRepository userRepository;

    private Container saveContainer(User provider, String origin, String destination,
                                    LocalDate departureDate, String available, boolean active) {
        return containerRepository.saveAndFlush(Container.builder()
                .provider(provider)
                .origin(origin)
                .destination(destination)
                .departureDate(departureDate)
                .containerType("40FT")
                .totalCapacityCbm(new BigDecimal("60.00"))
                .availableCapacityCbm(new BigDecimal(available))
                .pricePerCbm(new BigDecimal("80.00"))
                .active(active)
                .build());
    }

    @Test
    void specificationsShouldFilterCorrectlyAndExcludeInactivePastAndFullContainers() {
        User provider = userRepository.saveAndFlush(User.builder()
                .name("Spec Provider")
                .email("spec-provider@shipshare.test")
                .password("$2a$10$hash")
                .role(Role.PROVIDER)
                .companyName("SpecLine")
                .build());

        LocalDate today = LocalDate.now();
        Container matchSmall = saveContainer(provider, "SpecMumbai", "SpecDubai", today.plusDays(10), "10.00", true);
        Container matchLarge = saveContainer(provider, "SpecMumbai", "SpecSingapore", today.plusDays(20), "30.00", true);
        Container otherOrigin = saveContainer(provider, "SpecChennai", "SpecDubai", today.plusDays(10), "25.00", true);
        Container inactive = saveContainer(provider, "SpecMumbai", "SpecDubai", today.plusDays(10), "20.00", false);
        Container past = saveContainer(provider, "SpecMumbai", "SpecDubai", today.minusDays(1), "20.00", true);
        Container full = saveContainer(provider, "SpecMumbai", "SpecDubai", today.plusDays(10), "0.00", true);

        // Base eligibility + case-insensitive origin filter
        Specification<Container> originSpec = Specification
                .where(ContainerSpecifications.isActive())
                .and(ContainerSpecifications.departsOnOrAfter(today))
                .and(ContainerSpecifications.hasAvailableCapacity())
                .and(ContainerSpecifications.originContains("specmum"));

        List<Long> originIds = containerRepository.findAll(originSpec, PageRequest.of(0, 20))
                .getContent().stream().map(Container::getId).toList();
        assertThat(originIds).containsExactlyInAnyOrder(matchSmall.getId(), matchLarge.getId());
        assertThat(originIds).doesNotContain(otherOrigin.getId(), inactive.getId(), past.getId(), full.getId());

        // Destination filter
        Specification<Container> destSpec = Specification
                .where(ContainerSpecifications.isActive())
                .and(ContainerSpecifications.departsOnOrAfter(today))
                .and(ContainerSpecifications.hasAvailableCapacity())
                .and(ContainerSpecifications.destinationContains("specdub"));

        List<Long> destIds = containerRepository.findAll(destSpec, PageRequest.of(0, 20))
                .getContent().stream().map(Container::getId).toList();
        assertThat(destIds).containsExactlyInAnyOrder(matchSmall.getId(), otherOrigin.getId());

        // Combined: origin + required CBM + departure date
        Specification<Container> combinedSpec = originSpec
                .and(ContainerSpecifications.hasAtLeastCbm(new BigDecimal("20.00")))
                .and(ContainerSpecifications.departsOnOrAfter(today.plusDays(15)));

        List<Long> combinedIds = containerRepository.findAll(combinedSpec, PageRequest.of(0, 20))
                .getContent().stream().map(Container::getId).toList();
        assertThat(combinedIds).containsExactly(matchLarge.getId());
    }
}
