package bo.edu.uagrm.nexomrp.empresa;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EmpresaInitializer implements ApplicationRunner {

    private final EmpresaRepository empresaRepository;

    public EmpresaInitializer(EmpresaRepository empresaRepository) {
        this.empresaRepository = empresaRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Empresa empresa = empresaRepository.findByCodigoEmpresa("DEFAULT")
                .orElseGet(() -> empresaRepository.save(new Empresa("DEFAULT", "Empresa Principal Demo", "demo")));

        Empresa.defaultEmpresa().setId(empresa.getId());
        Empresa.defaultEmpresa().setCodigoEmpresa(empresa.getCodigoEmpresa());
        Empresa.defaultEmpresa().setRazonSocial(empresa.getRazonSocial());
        Empresa.defaultEmpresa().setDominioSlug(empresa.getDominioSlug());
        Empresa.defaultEmpresa().setTipoRubro(empresa.getTipoRubro());
        Empresa.defaultEmpresa().setActivo(empresa.isActivo());
        Empresa.defaultEmpresa().setCreadoEn(empresa.getCreadoEn());
    }
}
