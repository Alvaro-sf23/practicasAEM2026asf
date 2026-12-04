package com.minsaitviajes.core.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;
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

import com.day.cq.search.PredicateGroup;
import com.day.cq.search.Query;
import com.day.cq.search.QueryBuilder;
import com.day.cq.search.result.SearchResult;
import com.day.cq.tagging.Tag;
import com.day.cq.tagging.TagManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Model(
    adaptables = Resource.class,
    defaultInjectionStrategy = DefaultInjectionStrategy.OPTIONAL
)
public class InformacionDestacadaAutomaticModel {

    private static final Logger LOG =
        LoggerFactory.getLogger(InformacionDestacadaAutomaticModel.class);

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
    private String automaticTag;

    private List<FragmentItem> fragments = new ArrayList<>();

    private String selectedTagTitle;

    @PostConstruct
    protected void init() {

        if (!"automatic".equals(contentMode)) {
            return;
        }

        if (resourceResolver == null || queryBuilder == null) {
            LOG.error("No se ha podido obtener ResourceResolver o QueryBuilder");
            return;
        }

        if (automaticTag == null || automaticTag.trim().isEmpty()) {
            LOG.warn("No se ha seleccionado ningún tag para Información Destacada");
            return;
        }

        Session session = resourceResolver.adaptTo(Session.class);

        if (session == null) {
            LOG.error("No se ha podido obtener la sesión JCR");
            return;
        }

        resolveTagTitle();

        try {
            Map<String, String> predicates = buildPredicates();

            Query query = queryBuilder.createQuery(
                PredicateGroup.create(predicates),
                session
            );

            query.setHitsPerPage(1000);

            SearchResult result = query.getResult();

            Iterator<Resource> resources = result.getResources();

            while (resources.hasNext()) {

                Resource asset = resources.next();

                String masterPath =
                    asset.getPath() + "/jcr:content/data/master";

                Resource masterResource =
                    resourceResolver.getResource(masterPath);

                if (masterResource == null) {
                    continue;
                }

                FragmentItem item = createFragmentItem(
                    asset,
                    masterResource.getValueMap()
                );

                if (item != null) {
                    fragments.add(item);
                }
            }

            LOG.info(
                "Información Destacada: encontrados {} Content Fragments",
                fragments.size()
            );

        } catch (Exception e) {
            LOG.error(
                "Error buscando Content Fragments para Información Destacada",
                e
            );
        }
    }

    private Map<String, String> buildPredicates() {

        Map<String, String> predicates = new HashMap<>();

        predicates.put("path", DAM_PATH);
        predicates.put("type", "dam:Asset");

        predicates.put("3_property", "jcr:content/contentFragment");
        predicates.put("3_property.value", "true");

        if ("destino".equals(fragmentType)) {

            predicates.put(
                "1_property",
                "jcr:content/data/cq:model"
            );
            predicates.put("1_property.value", DESTINO_MODEL);

        } else if ("sitio-de-interes".equals(fragmentType)) {

            predicates.put(
                "1_property",
                "jcr:content/data/cq:model"
            );
            predicates.put("1_property.value", SITIO_MODEL);

        } else {

            predicates.put("1_group.p.or", "true");

            predicates.put(
                "1_group.1_property",
                "jcr:content/data/cq:model"
            );
            predicates.put(
                "1_group.1_property.value",
                DESTINO_MODEL
            );

            predicates.put(
                "1_group.2_property",
                "jcr:content/data/cq:model"
            );
            predicates.put(
                "1_group.2_property.value",
                SITIO_MODEL
            );
        }

        predicates.put(
            "2_property",
            "jcr:content/data/master/listaDeTags"
        );
        predicates.put("2_property.value", automaticTag);

        return predicates;
    }

    private FragmentItem createFragmentItem(
        Resource asset,
        ValueMap data
    ) {

        String model = getModelPath(asset);

        String title;
        String description;
        String type;

        if (DESTINO_MODEL.equals(model)) {

            title = data.get("ttulo", String.class);
            description = data.get("descripcion", String.class);
            type = "destino";

        } else if (SITIO_MODEL.equals(model)) {

            title = data.get("titulo", String.class);
            description = data.get("descripcin", String.class);
            type = "sitio-de-interes";

        } else {
            return null;
        }

        String image = data.get("imagen", String.class);

        FragmentItem item = new FragmentItem();

        item.setTitle(title);
        item.setDescription(description);
        item.setImage(image);
        item.setPath(asset.getPath());
        item.setType(type);

        return item;
    }

    private String getModelPath(Resource asset) {

        Resource dataResource = resourceResolver.getResource(
            asset.getPath() + "/jcr:content/data"
        );

        if (dataResource == null) {
            return null;
        }

        return dataResource.getValueMap().get("cq:model", String.class);
    }

    private void resolveTagTitle() {

        TagManager tagManager =
            resourceResolver.adaptTo(TagManager.class);

        if (tagManager == null) {
            selectedTagTitle = automaticTag;
            return;
        }

        Tag tag = tagManager.resolve(automaticTag);

        if (tag != null) {
            selectedTagTitle = tag.getTitle();
        } else {
            selectedTagTitle = automaticTag;
        }
    }

    public List<FragmentItem> getFragments() {
        return Collections.unmodifiableList(fragments);
    }

    public boolean isContentFound() {
        return !fragments.isEmpty();
    }

    public String getSelectedTagTitle() {
        return selectedTagTitle;
    }

    public static class FragmentItem {

        private String title;
        private String description;
        private String image;
        private String path;
        private String type;

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getImage() {
            return image;
        }

        public void setImage(String image) {
            this.image = image;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }
    }
}
