package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.api.error.CountryNotFoundException;
import com.loop.dfs.rdas.api.error.InvalidRequestException;
import com.loop.dfs.rdas.api.error.ReferenceDataUnavailableException;
import com.loop.dfs.rdas.domain.model.Continent;
import com.loop.dfs.rdas.domain.model.Country;
import com.loop.dfs.rdas.domain.model.Currency;
import com.loop.dfs.rdas.domain.model.Language;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Read-side query service. All operations run entirely against the in-memory
 * snapshot, so they are network-free and fast regardless of inbound load.
 *
 * <p>Stable, high-hit-rate lookups (single-country detail, currency peers, the
 * reference lists) are cached in the Caffeine L1 cache and evicted on refresh.
 * The free-form search is intentionally not cached: its key space is large, its
 * hit rate low, and querying ~250 in-memory records is already sub-millisecond.
 */
@Service
public class CountryQueryService {

    /** Allow-list of sortable fields -> comparator. Guards against arbitrary property injection via the API. */
    private static final Map<String, Comparator<Country>> SORTABLE = Map.of(
            "name", Comparator.comparing(Country::name, nullSafe()),
            "isoCode", Comparator.comparing(Country::isoCode, nullSafe()),
            "capitalCity", Comparator.comparing(Country::capitalCity, nullSafe()),
            "continentName", Comparator.comparing(Country::continentName, nullSafe()),
            "currencyCode", Comparator.comparing(Country::currencyCode, nullSafe())
    );

    private final ReferenceDataService referenceDataService;

    public CountryQueryService(ReferenceDataService referenceDataService) {
        this.referenceDataService = referenceDataService;
    }

    public Page<Country> search(CountrySearchCriteria criteria, Pageable pageable) {
        ReferenceDataSnapshot snapshot = requireSnapshot();
        Comparator<Country> comparator = buildComparator(pageable.getSort());
        Predicate<Country> predicate = buildPredicate(criteria);

        List<Country> matched = snapshot.countries().stream()
                .filter(predicate)
                .sorted(comparator)
                .toList();

        return paginate(matched, pageable);
    }

    @Cacheable(cacheNames = "countryByIso", key = "#isoCode.toUpperCase()")
    public Country getByIsoCode(String isoCode) {
        return requireSnapshot().findByIsoCode(isoCode)
                .orElseThrow(() -> new CountryNotFoundException(isoCode));
    }

    /** Countries that share the same currency as the given country (excluding the country itself). */
    public Page<Country> findCurrencyPeers(String isoCode, Pageable pageable) {
        ReferenceDataSnapshot snapshot = requireSnapshot();
        Country target = snapshot.findByIsoCode(isoCode)
                .orElseThrow(() -> new CountryNotFoundException(isoCode));
        String currency = target.currencyCode();

        Comparator<Country> comparator = buildComparator(pageable.getSort());
        List<Country> peers = snapshot.countries().stream()
                .filter(c -> currency != null && currency.equalsIgnoreCase(c.currencyCode()))
                .filter(c -> !c.isoCode().equalsIgnoreCase(target.isoCode()))
                .sorted(comparator)
                .toList();

        return paginate(peers, pageable);
    }

    @Cacheable(cacheNames = "continents")
    public List<Continent> continents() {
        return requireSnapshot().continents();
    }

    @Cacheable(cacheNames = "currencies")
    public List<Currency> currencies() {
        return requireSnapshot().currencies();
    }

    @Cacheable(cacheNames = "languages")
    public List<Language> languages() {
        return requireSnapshot().countries().stream()
                .flatMap(c -> c.languages().stream())
                .filter(l -> l.isoCode() != null && !l.isoCode().isBlank())
                .distinct()
                .sorted(Comparator.comparing(Language::name, nullSafe()))
                .toList();
    }

    // --- helpers ---

    private ReferenceDataSnapshot requireSnapshot() {
        ReferenceDataSnapshot snapshot = referenceDataService.current();
        if (snapshot.isEmpty()) {
            throw new ReferenceDataUnavailableException(
                    "Reference data is not yet available. The service is initialising or the upstream is unreachable.");
        }
        return snapshot;
    }

    private Predicate<Country> buildPredicate(CountrySearchCriteria criteria) {
        Predicate<Country> predicate = c -> true;
        if (StringUtils.hasText(criteria.name())) {
            String needle = criteria.name().toLowerCase(Locale.ROOT);
            predicate = predicate.and(c -> c.name() != null
                    && c.name().toLowerCase(Locale.ROOT).contains(needle));
        }
        if (StringUtils.hasText(criteria.continent())) {
            String value = criteria.continent();
            predicate = predicate.and(c -> value.equalsIgnoreCase(c.continentCode())
                    || value.equalsIgnoreCase(c.continentName()));
        }
        if (StringUtils.hasText(criteria.currency())) {
            String value = criteria.currency();
            predicate = predicate.and(c -> value.equalsIgnoreCase(c.currencyCode()));
        }
        if (StringUtils.hasText(criteria.language())) {
            String value = criteria.language();
            predicate = predicate.and(c -> c.languages().stream()
                    .anyMatch(l -> value.equalsIgnoreCase(l.isoCode()) || value.equalsIgnoreCase(l.name())));
        }
        return predicate;
    }

    private Comparator<Country> buildComparator(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return SORTABLE.get("name");
        }
        Comparator<Country> comparator = null;
        for (Sort.Order order : sort) {
            Comparator<Country> next = SORTABLE.get(order.getProperty());
            if (next == null) {
                throw new InvalidRequestException("Unsupported sort property '" + order.getProperty()
                        + "'. Allowed: " + SORTABLE.keySet());
            }
            if (order.isDescending()) {
                next = next.reversed();
            }
            comparator = (comparator == null) ? next : comparator.thenComparing(next);
        }
        return comparator;
    }

    private Page<Country> paginate(List<Country> all, Pageable pageable) {
        int total = all.size();
        int from = (int) Math.min(pageable.getOffset(), total);
        int to = Math.min(from + pageable.getPageSize(), total);
        return new PageImpl<>(all.subList(from, to), pageable, total);
    }

    private static Comparator<String> nullSafe() {
        return Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
    }
}
