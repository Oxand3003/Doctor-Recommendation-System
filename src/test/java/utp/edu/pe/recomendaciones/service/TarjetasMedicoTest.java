package utp.edu.pe.recomendaciones.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import jakarta.persistence.EntityManagerFactory;
import utp.edu.pe.recomendaciones.dto.DoctorProfileView;
import utp.edu.pe.recomendaciones.dto.TarjetaMedicoView;
import utp.edu.pe.recomendaciones.model.Medico;
import utp.edu.pe.recomendaciones.model.enums.EstadoUsuario;

/**
 * Tarjetas de médicos (buscador del inicio y página de especialidad): muestran lo mismo que el perfil completo y
 * se arman con un número fijo de consultas, sin importar cuántos médicos haya. Antes se armaba el perfil completo
 * de cada uno (~11 consultas por médico): con la base en otro servidor, el buscador con 241 médicos tardaba minutos.
 * Usa su propia base en memoria para no depender de lo que crearon otras pruebas.
 */
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tarjetas-medico;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
class TarjetasMedicoTest extends BaseMedicosTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    @Autowired DoctorProfileService perfiles;
    @Autowired DoctorSearchService buscador;
    @Autowired EntityManagerFactory emf;

    private List<Long> activos() {
        return medicos.findByUsuarioEstadoOrderByRatingPromedioDesc(EstadoUsuario.ACTIVO).stream()
                .map(Medico::getId).toList();
    }

    @Test
    void laTarjetaMuestraLoMismoQueElPerfil() {
        medicoActivo();                       // sin horarios, sin sede ni foto: también debe coincidir
        List<Long> ids = activos();
        LocalDate manana = LocalDate.now(LIMA).plusDays(1);

        List<TarjetaMedicoView> tarjetas = perfiles.tarjetas(ids, manana);

        assertThat(tarjetas).extracting(TarjetaMedicoView::id).containsExactlyElementsOf(ids);
        for (TarjetaMedicoView t : tarjetas) {
            DoctorProfileView p = perfiles.getProfile(t.id());
            assertThat(t.nombreCompleto()).isEqualTo(p.nombreCompleto());
            assertThat(t.iniciales()).isEqualTo(p.iniciales());
            assertThat(t.especialidad()).isEqualTo(p.especialidad());
            assertThat(t.sede()).isEqualTo(p.sede());
            assertThat(t.consultorio()).isEqualTo(p.consultorio());
            assertThat(t.precio()).isEqualTo(p.precio());
            assertThat(t.rating()).isEqualTo(p.rating());
            assertThat(t.totalValoraciones()).isEqualTo(p.totalValoraciones());
            assertThat(t.biografia()).isEqualTo(p.biografia());
            assertThat(t.horarios()).isEqualTo(p.horarios());
            assertThat(t.presencial()).isEqualTo(p.presencial());
            assertThat(t.teleconsulta()).isEqualTo(p.teleconsulta());
            assertThat(t.modalidadInicial()).isEqualTo(p.modalidadInicial());
            assertThat(t.fotoPerfilId()).isEqualTo(p.fotoPerfilId());
            // Los turnos del día son los mismos que muestra el perfil al elegir una fecha.
            assertThat(t.turnos()).isEqualTo(perfiles.getSlots(t.id(), manana, null));
        }
        // Al menos un médico de la demo atiende y tiene turnos ese día: la comparación no es trivial.
        assertThat(tarjetas).anySatisfy(t -> assertThat(t.turnos()).isNotEmpty());
    }

    @Test
    void sinFechaNoTraeTurnosYUnaFechaPasadaTampoco() {
        List<Long> ids = activos();
        assertThat(perfiles.tarjetas(ids, null)).allSatisfy(t -> assertThat(t.turnos()).isEmpty());
        assertThat(perfiles.tarjetas(ids, LocalDate.now(LIMA).minusDays(1))).allSatisfy(t -> assertThat(t.turnos()).isEmpty());
        assertThat(perfiles.tarjetas(List.of(), null)).isEmpty();
    }

    /** Consultas SQL que hace una búsqueda sin filtros (la más pesada: devuelve a todos los médicos). */
    private long consultasDelBuscador(LocalDate fecha) {
        Statistics estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.clear();
        buscador.search(null, null, null, fecha, null);
        return estadisticas.getPrepareStatementCount();
    }

    @Test
    void elBuscadorNoHaceConsultasPorCadaMedico() {
        LocalDate manana = LocalDate.now(LIMA).plusDays(1);
        for (int i = 0; i < 5; i++) medicoActivo();
        long sinFechaConPocos = consultasDelBuscador(null);
        long conFechaConPocos = consultasDelBuscador(manana);

        for (int i = 0; i < 25; i++) medicoActivo();
        long sinFechaConMuchos = consultasDelBuscador(null);
        long conFechaConMuchos = consultasDelBuscador(manana);

        // Con 25 médicos más, el número de consultas debe quedar casi igual (antes crecía en ~11 por médico).
        assertThat(sinFechaConMuchos - sinFechaConPocos)
                .as("sin fecha: %d consultas con pocos médicos, %d con muchos", sinFechaConPocos, sinFechaConMuchos)
                .isLessThanOrEqualTo(2);
        assertThat(conFechaConMuchos - conFechaConPocos)
                .as("con fecha: %d consultas con pocos médicos, %d con muchos", conFechaConPocos, conFechaConMuchos)
                .isLessThanOrEqualTo(2);
    }
}
