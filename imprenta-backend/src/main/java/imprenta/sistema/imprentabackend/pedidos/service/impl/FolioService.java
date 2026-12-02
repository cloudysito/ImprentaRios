package imprenta.sistema.imprentabackend.pedidos.service.impl;

import imprenta.sistema.imprentabackend.pedidos.model.ContadorFolio;
import imprenta.sistema.imprentabackend.pedidos.service.IFolioService;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class FolioService implements IFolioService {

    private final MongoTemplate mongoTemplate;

    public FolioService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public String generarFolio() {
        int anio = LocalDate.now().getYear();
        String idContador = "PED-" + anio;

        ContadorFolio contador = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(idContador)),
                new Update().inc("valor", 1),
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                ContadorFolio.class
        );

        if (contador == null) {
            throw new IllegalStateException("No se pudo generar el folio del pedido");
        }

        return idContador + "-" + String.format("%04d", contador.getValor());
    }
}