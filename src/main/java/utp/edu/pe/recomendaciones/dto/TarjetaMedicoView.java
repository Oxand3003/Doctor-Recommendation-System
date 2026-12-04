package utp.edu.pe.recomendaciones.dto;

import java.util.List;

import utp.edu.pe.recomendaciones.dto.DoctorProfileView.ConsultorioView;

/**
 * Lo que muestran las tarjetas de médicos del buscador del inicio y de la página de especialidad: un subconjunto
 * de {@link DoctorProfileView}, con los mismos nombres y el mismo formato. Se arma para muchos médicos a la vez
 * (DoctorProfileService.tarjetas) sin cargar formación, servicios, reseñas ni galería, que las tarjetas no usan.
 *
 * @param turnos turnos del día pedido (vacío si no se pidió una fecha)
 */
public record TarjetaMedicoView(
        Long id,
        String nombreCompleto,
        String iniciales,
        String especialidad,
        String sede,
        ConsultorioView consultorio,
        String precio,
        String rating,
        int totalValoraciones,
        String biografia,
        List<String> horarios,
        boolean presencial,
        boolean teleconsulta,
        String modalidadInicial,
        Long fotoPerfilId,
        List<SlotView> turnos) { }
