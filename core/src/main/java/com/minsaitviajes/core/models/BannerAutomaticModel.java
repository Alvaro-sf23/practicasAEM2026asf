package com.minsaitviajes.core.models;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.jcr.Session;

import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ValueMap;
import org.apache.sling.models.annotations.DefaultInjectionStrategy;
import org.apache.sling.models.annotations.Model;
import org.apache.sling.models.annotations.injectorspecific.OSGiService;
import org.apache.sling.models.annotations.injectorspecific.Self;
import org.apache.sling.models.annotations.injectorspecific.SlingObject;
import org.apache.sling.models.annotations.injectorspecific.ValueMapValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.day.cq.search.PredicateGroup;
import com.day.cq.search.Query;
import com.day.cq.search.QueryBuilder;
import com.day.cq.search.result.SearchResult;

@Model(
    adaptables = Resource.class,
    defaultInjectionStrategy = DefaultInjectionStrategy.OPTIONAL
)
public class BannerAutomaticModel {

    private static final Logger LOG =
            LoggerFactory.getLogger(BannerAutomaticModel.class);

    private static final String DAM_PATH =
            "/content/dam/minsait-viajes";

    private static final String DESTINO_MODEL =
            "/conf/minsait-viajes/settings/dam/cfm/models/destino";

    private static final String SITIO_MODEL =
            "/conf/minsait-viajes/settings/dam/cfm/models/sitio-de-interes";

    @Self
    private Resource currentResource;

    @SlingObject
    private ResourceResolver resourceResolver;

    @OSGiService
    private QueryBuilder queryBuilder;

    @ValueMapValue
    private String contentMode;

    @ValueMapValue
    private String fragmentType;

    @ValueMapValue
    private String tag;

    private String title;
    private String description;
    private String image;

    private boolean contentFound;

    /**
     * Inicializa el modelo y recupera el primer Content Fragment
     * cuando el banner está configurado en modo automático.
     */
    @javax.annotation.PostConstruct
    protected void init() {

        if (!"automatic".equals(contentMode)) {
            return;
        }

        if (resourceResolver == null || queryBuilder == null) {
            LOG.error("No se pudo obtener QueryBuilder o ResourceResolver.");
            return;
        }

        ResourceResolver resolver = resourceResolver;
        Session session = resolver.adaptTo(Session.class);

        if (session == null) {
            LOG.error("No se pudo obtener la sesión JCR.");
            return;
        }

        try {
            Map<String, String> predicates = buildPredicates();

            Query query = queryBuilder.createQuery(
                    PredicateGroup.create(predicates),
                    session
            );

            query.setHitsPerPage(1);

            SearchResult result = query.getResult();
            Iterator<Resource> resources = result.getResources();

            if (!resources.hasNext()) {
                LOG.info("No se encontraron Content Fragments para el banner.");
                return;
            }

            Resource asset = resources.next();

            Resource masterData = resolver.getResource(
                    asset.getPath() + "/jcr:content/data/master"
            );

            if (masterData == null) {
                LOG.warn("No se encontró el nodo master del fragmento: {}",
                        asset.getPath());
                return;
            }

            readFragmentData(masterData.getValueMap());

        } catch (Exception e) {
            LOG.error("Error al recuperar el Content Fragment del banner.", e);
        }
    }

    /**
     * Construye los predicados de Query Builder.
     */
    private Map<String, String> buildPredicates() {

        Map<String, String> predicates = new HashMap<>();

        predicates.put("path", DAM_PATH);
        predicates.put("type", "dam:Asset");
        predicates.put("property", "jcr:content/contentFragment");
        predicates.put("property.value", "true");

        boolean filterByTag = tag != null && !tag.trim().isEmpty();

        if ("destino".equals(fragmentType)) {

            predicates.put("1_property", "jcr:content/data/cq:model");
            predicates.put("1_property.value", DESTINO_MODEL);

        } else if ("sitio-de-interes".equals(fragmentType)) {

            predicates.put("1_property", "jcr:content/data/cq:model");
            predicates.put("1_property.value", SITIO_MODEL);

        } else {

            // Si se selecciona "Todos", acepta cualquiera de los dos modelos.
            predicates.put("1_group.p.or", "true");

            predicates.put("1_group.1_property",
                    "jcr:content/data/cq:model");
            predicates.put("1_group.1_property.value", DESTINO_MODEL);

            predicates.put("1_group.2_property",
                    "jcr:content/data/cq:model");
            predicates.put("1_group.2_property.value", SITIO_MODEL);
        }

        if (filterByTag) {
            predicates.put("2_property",
                    "jcr:content/data/master/listaDeTags");
            predicates.put("2_property.value", tag.trim());
        }

        predicates.put("p.limit", "1");

        return predicates;
    }

    /**
     * Lee los campos del Content Fragment según su modelo.
     */
    private void readFragmentData(ValueMap data) {

        if ("destino".equals(fragmentType)) {
            title = data.get("ttulo", String.class);
            description = data.get("descripcion", String.class);

        } else if ("sitio-de-interes".equals(fragmentType)) {
            title = data.get("titulo", String.class);
            description = data.get("descripcin", String.class);

        } else {
            // En "Todos", detectamos el modelo por los campos disponibles.
            title = data.get("titulo", String.class);

            if (title != null) {
                description = data.get("descripcin", String.class);
            } else {
                title = data.get("ttulo", String.class);
                description = data.get("descripcion", String.class);
            }
        }

        image = data.get("imagen", String.class);

        contentFound = title != null
                || description != null
                || image != null;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getImage() {
        return image;
    }

    public boolean isContentFound() {
        return contentFound;
    }
}
