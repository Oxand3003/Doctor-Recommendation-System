package utp.edu.pe.recomendaciones.config;

import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Carga por lotes: al recorrer una lista de médicos, Hibernate trae sus usuarios, especialidades y sedes de
 * hasta 100 en una sola consulta en vez de una por médico. En producción la base está en otro servidor
 * (Render -> VPS) y cada consulta cuesta ~80 ms: el panel de administrador con 241 médicos pasó de 273
 * consultas (~22 s) a 19.
 * <p>
 * Va en código y no en application.properties porque las pruebas usan su propio archivo de propiedades:
 * así la app y las pruebas (PanelAdminConsultasTest) funcionan igual.
 */
@Configuration
public class ConsultasConfig {

    static final int TAMANO_LOTE = 100;

    @Bean
    HibernatePropertiesCustomizer cargaPorLotes() {
        return propiedades -> propiedades.putIfAbsent("hibernate.default_batch_fetch_size", TAMANO_LOTE);
    }
}
