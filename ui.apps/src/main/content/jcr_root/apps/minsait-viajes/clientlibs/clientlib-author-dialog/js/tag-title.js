
(function () {
    "use strict";

    function removeTagNamespace() {
        var tagFields = document.querySelectorAll(
            'foundation-autocomplete.cq-ui-tagfield[name="./cq:tags"], ' +
            'foundation-autocomplete.cq-ui-tagfield[name="./automaticTag"]'
        );

        tagFields.forEach(function (field) {
            var labels = field.querySelectorAll("coral-tag-label");

            labels.forEach(function (label) {
                var text = label.textContent.trim();
                var separator = text.indexOf(":");

                if (separator !== -1) {
                    label.textContent = text.substring(separator + 1).trim();
                }
            });
        });
    }

    function updateContributionMode() {
        var modeField = document.querySelector(
            '[name="./contentMode"]'
        );

        if (!modeField) {
            return;
        }

        var selectedMode = modeField.value || "manual";

        var containers = document.querySelectorAll(
            ".informaciondestacada-mode"
        );

        containers.forEach(function (container) {
            var targetValue = container.getAttribute(
                "data-showhidetargetvalue"
            );

            container.classList.toggle(
                "hide",
                targetValue !== selectedMode
            );
        });
    }

    /**
     * Inicializa el comportamiento del diálogo.
     */
    function init() {
        updateContributionMode();
        removeTagNamespace();

        var modeField = document.querySelector(
            '[name="./contentMode"]'
        );

        if (modeField && !modeField.dataset.modeListenerAttached) {
            modeField.addEventListener("change", updateContributionMode);
            modeField.dataset.modeListenerAttached = "true";
        }
    }

    // AEM puede cargar el diálogo dinámicamente.
    document.addEventListener("foundation-contentloaded", init);

    document.addEventListener(
        "change",
        function (event) {
            if (event.target.matches('[name="./contentMode"]')) {
                updateContributionMode();
            }
        }
    );

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", init);
    } else {
        init();
    }

    // Mantiene el comportamiento cuando AEM actualiza los campos del diálogo.
    var observer = new MutationObserver(function () {
        removeTagNamespace();
    });

    if (document.body) {
        observer.observe(document.body, {
            childList: true,
            subtree: true,
            characterData: true
        });
    }
})();
