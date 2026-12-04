package utp.edu.pe.recomendaciones.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import utp.edu.pe.recomendaciones.dto.ClinicOption;
import utp.edu.pe.recomendaciones.dto.DoctorSearchResult;
import utp.edu.pe.recomendaciones.dto.SlotView;
import utp.edu.pe.recomendaciones.dto.TarjetaMedicoView;
import utp.edu.pe.recomendaciones.model.Medico;
import utp.edu.pe.recomendaciones.model.enums.EstadoUsuario;
import utp.edu.pe.recomendaciones.repository.MedicoRepository;

@Service
public class DoctorSearchService {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final MedicoRepository medicos;
    private final DoctorProfileService profiles;
    private final Set<String> distritosPermitidos;

    public DoctorSearchService(MedicoRepository medicos, DoctorProfileService profiles,
                               @Value("${medicerca.distritos-permitidos}") List<String> distritosPermitidos) {
        this.medicos = medicos;
        this.profiles = profiles;
        this.distritosPermitidos = distritosPermitidos.stream()
                .map(this::normalize).collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    public List<DoctorSearchResult> search(String specialty, String district, String clinic, LocalDate date, LocalTime time) {
        if (time != null && date == null) {
            throw new IllegalArgumentException("Selecciona una fecha para filtrar por horario.");
        }
        if (date != null && date.isBefore(LocalDate.now(LIMA))) {
            throw new IllegalArgumentException("La fecha debe ser hoy o posterior.");
        }

        String specialtyFilter = normalize(specialty);
        String districtFilter = normalize(district);
        String clinicFilter = normalize(clinic);
        if (!districtFilter.isEmpty() && !distritosPermitidos.contains(districtFilter)) {
            throw new IllegalArgumentException("El distrito seleccionado no está permitido.");
        }
        List<Long> encontrados = medicos.findByUsuarioEstadoOrderByRatingPromedioDesc(EstadoUsuario.ACTIVO).stream()
                .filter(m -> specialtyFilter.isEmpty() || normalize(m.getEspecialidad().getNombre()).contains(specialtyFilter))
                .filter(m -> districtFilter.isEmpty() || (m.getEstablecimiento() != null
                        && m.getEstablecimiento().getDistrito() != null
                        && normalize(m.getEstablecimiento().getDistrito().getNombre()).contains(districtFilter)))
                .filter(m -> clinicFilter.isEmpty() || (m.getEstablecimiento() != null
                        && normalize(m.getEstablecimiento().getNombre()).contains(clinicFilter)))
                .map(Medico::getId)
                .toList();
        // Todas las tarjetas de una vez (antes se armaba el perfil completo de cada médico: ~11 consultas por médico).
        return profiles.tarjetas(encontrados, date).stream()
                .map(t -> result(t, date, time))
                .filter(r -> r != null)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ClinicOption> clinicOptions() {
        return medicos.findByUsuarioEstadoOrderByRatingPromedioDesc(EstadoUsuario.ACTIVO).stream()
                .map(Medico::getEstablecimiento)
                .filter(e -> e != null && e.getNombre() != null)
                .map(e -> new ClinicOption(e.getNombre(), e.getDistrito() == null ? "" : e.getDistrito().getNombre()))
                .distinct()
                .sorted(Comparator.comparing(ClinicOption::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ClinicOption::district, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> districtOptions() {
        return distritosPermitidos.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private DoctorSearchResult result(TarjetaMedicoView tarjeta, LocalDate date, LocalTime time) {
        List<String> times = date == null ? List.of() : tarjeta.turnos().stream()
                .filter(SlotView::disponible)
                .map(SlotView::hora)
                // "Desde la hora": los turnos reales no siempre caen en la hora exacta (p. ej. 09:40, 10:20).
                .filter(hour -> time == null || !LocalTime.parse(hour).isBefore(time))
                .toList();
        if (date != null && times.isEmpty()) return null;

        String district = tarjeta.consultorio() == null ? null : tarjeta.consultorio().distrito();
        String clinic = tarjeta.consultorio() == null ? tarjeta.sede() : tarjeta.consultorio().nombre();
        return new DoctorSearchResult(tarjeta.id(), tarjeta.nombreCompleto(), tarjeta.iniciales(),
                tarjeta.especialidad(), clinic, district, tarjeta.rating(), tarjeta.totalValoraciones(),
                tarjeta.precio(), tarjeta.fotoPerfilId() == null ? null : "/doctor/foto/" + tarjeta.fotoPerfilId(), times);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
