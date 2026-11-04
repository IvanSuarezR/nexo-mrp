package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;

@Service
@Transactional
public class SettingsService {

    private final ParametroSistemaRepository parametroSistemaRepository;
    private final CalendarioFabricaRepository calendarioFabricaRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;

    public SettingsService(
            ParametroSistemaRepository parametroSistemaRepository,
            CalendarioFabricaRepository calendarioFabricaRepository,
            UnidadMedidaRepository unidadMedidaRepository) {
        this.parametroSistemaRepository = parametroSistemaRepository;
        this.calendarioFabricaRepository = calendarioFabricaRepository;
        this.unidadMedidaRepository = unidadMedidaRepository;
    }

    // --- Parámetros de Sistema ---
    @Transactional(readOnly = true)
    public SettingsDtos.ParametroSistemaResponse getConfiguracion() {
        ParametroSistema param = parametroSistemaRepository.findCurrentConfig()
                .orElseGet(() -> new ParametroSistema(12, "SEMANA", "BOB"));
        return SettingsDtos.ParametroSistemaResponse.from(param);
    }

    public SettingsDtos.ParametroSistemaResponse updateConfiguracion(SettingsDtos.UpdateParametroSistemaRequest request) {
        ParametroSistema param = parametroSistemaRepository.findCurrentConfig()
                .orElseGet(() -> new ParametroSistema(12, "SEMANA", "BOB"));

        param.setHorizonteSemanas(request.horizonteSemanas());
        param.setUnidadTiempoDefecto(request.unidadTiempoDefecto().trim());
        param.setMoneda(request.moneda().trim());

        return SettingsDtos.ParametroSistemaResponse.from(parametroSistemaRepository.save(param));
    }

    // --- Calendario de Fábrica ---
    @Transactional(readOnly = true)
    public List<SettingsDtos.CalendarioResponse> listCalendario(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("El parámetro 'desde' no puede ser posterior a 'hasta'.");
        }
        List<CalendarioFabrica> dias;
        if (desde != null && hasta != null) {
            dias = calendarioFabricaRepository.findByFechaBetweenOrderByFechaAsc(desde, hasta);
        } else {
            dias = calendarioFabricaRepository.findAllByOrderByFechaAsc();
        }
        return dias.stream().map(SettingsDtos.CalendarioResponse::from).toList();
    }

    public SettingsDtos.CalendarioResponse createDiaCalendario(SettingsDtos.CreateCalendarioRequest request) {
        validarMotivoCalendario(request.esLaborable(), request.motivoNoLaborable());
        if (calendarioFabricaRepository.existsByFecha(request.fecha())) {
            throw new ConflictException("Ya existe una entrada en el calendario para la fecha: "
                    + request.fecha().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        }
        CalendarioFabrica entity = new CalendarioFabrica(
                request.fecha(),
                request.esLaborable(),
                request.motivoNoLaborable() != null ? request.motivoNoLaborable().trim() : null
        );
        return SettingsDtos.CalendarioResponse.from(calendarioFabricaRepository.save(entity));
    }

    public SettingsDtos.CalendarioResponse updateDiaCalendario(Long id, SettingsDtos.UpdateCalendarioRequest request) {
        validarMotivoCalendario(request.esLaborable(), request.motivoNoLaborable());
        CalendarioFabrica entity = calendarioFabricaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Día de calendario no encontrado con ID: " + id));

        entity.setEsLaborable(request.esLaborable());
        entity.setMotivoNoLaborable(request.motivoNoLaborable() != null ? request.motivoNoLaborable().trim() : null);

        return SettingsDtos.CalendarioResponse.from(calendarioFabricaRepository.save(entity));
    }

    private void validarMotivoCalendario(Boolean esLaborable, String motivoNoLaborable) {
        boolean tieneMotivo = motivoNoLaborable != null && !motivoNoLaborable.isBlank();
        if (Boolean.TRUE.equals(esLaborable) && tieneMotivo) {
            throw new BadRequestException("Un día laborable no debe tener motivo no laborable.");
        }
        if (Boolean.FALSE.equals(esLaborable) && !tieneMotivo) {
            throw new BadRequestException("Un día no laborable requiere un motivo.");
        }
    }

    public void deleteDiaCalendario(Long id) {
        CalendarioFabrica entity = calendarioFabricaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Día de calendario no encontrado con ID: " + id));
        calendarioFabricaRepository.delete(entity);
    }

    // --- Unidades de Medida ---
    @Transactional(readOnly = true)
    public List<SettingsDtos.UnidadMedidaResponse> listUnidadesMedida() {
        return unidadMedidaRepository.findAll().stream()
                .map(SettingsDtos.UnidadMedidaResponse::from)
                .toList();
    }

    public SettingsDtos.UnidadMedidaResponse createUnidadMedida(SettingsDtos.CreateUnidadMedidaRequest request) {
        String nombre = request.nombre().trim();
        String simbolo = request.simbolo().trim();

        if (unidadMedidaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictException("Ya existe una unidad de medida con el nombre: " + nombre);
        }
        if (unidadMedidaRepository.existsBySimboloIgnoreCase(simbolo)) {
            throw new ConflictException("Ya existe una unidad de medida con el símbolo: " + simbolo);
        }

        UnidadMedida entity = new UnidadMedida(nombre, simbolo);
        return SettingsDtos.UnidadMedidaResponse.from(unidadMedidaRepository.save(entity));
    }

    public SettingsDtos.UnidadMedidaResponse updateUnidadMedida(Long id, SettingsDtos.UpdateUnidadMedidaRequest request) {
        UnidadMedida entity = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Unidad de medida no encontrada con ID: " + id));

        String nombre = request.nombre().trim();
        String simbolo = request.simbolo().trim();

        if (unidadMedidaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new ConflictException("Ya existe una unidad de medida con el nombre: " + nombre);
        }
        if (unidadMedidaRepository.existsBySimboloIgnoreCaseAndIdNot(simbolo, id)) {
            throw new ConflictException("Ya existe una unidad de medida con el símbolo: " + simbolo);
        }

        entity.setNombre(nombre);
        entity.setSimbolo(simbolo);

        return SettingsDtos.UnidadMedidaResponse.from(unidadMedidaRepository.save(entity));
    }
}
