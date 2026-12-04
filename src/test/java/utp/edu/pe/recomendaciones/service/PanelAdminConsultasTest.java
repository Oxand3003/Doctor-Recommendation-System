package utp.edu.pe.recomendaciones.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import jakarta.persistence.EntityManagerFactory;

/**
 * El panel de administrador no debe hacer una consulta por cada médico: en producción la base está en otro
 * servidor y cada consulta cuesta ~80 ms (con 241 médicos, 273 consultas eran ~22 s; con carga por lotes, 19).
 * Usa su propia base en memoria para no depender de lo que crearon otras pruebas.
 */
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:panel-admin-consultas;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
class PanelAdminConsultasTest extends BaseMedicosTest {

    @Autowired EntityManagerFactory emf;

    /** Consultas SQL que hace el panel para cargar sus datos. */
    private long consultasDelPanel() {
        Statistics estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.clear();
        admin.datos();
        return estadisticas.getPrepareStatementCount();
    }

    @Test
    void elPanelNoHaceUnaConsultaPorCadaMedico() {
        for (int i = 0; i < 5; i++) medicoActivo();
        long conPocosMedicos = consultasDelPanel();

        for (int i = 0; i < 25; i++) medicoActivo();
        long conMuchosMedicos = consultasDelPanel();

        // Con 25 médicos más, el número de consultas debe quedar casi igual (sin carga por lotes crecía en ~25).
        assertThat(conMuchosMedicos - conPocosMedicos)
                .as("consultas con 5 médicos: %d; con 30: %d", conPocosMedicos, conMuchosMedicos)
                .isLessThanOrEqualTo(2);
    }
}
