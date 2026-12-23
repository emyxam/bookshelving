// Scan du code-barres ISBN d'un livre (caméra en direct, photo ou saisie manuelle),
// puis recherche du livre côté serveur et marquage comme lu.
(() => {
    const video = document.getElementById('video');
    const startBtn = document.getElementById('start-btn');
    const stopBtn = document.getElementById('stop-btn');
    const liveSection = document.getElementById('live-section');
    const insecureWarning = document.getElementById('insecure-warning');
    const photoInput = document.getElementById('photo-input');
    const manualForm = document.getElementById('manual-form');
    const manualIsbn = document.getElementById('manual-isbn');
    const statusEl = document.getElementById('status');
    const resultEl = document.getElementById('result');

    const reader = new ZXingBrowser.BrowserMultiFormatReader();
    let controls = null;
    let scanning = false;
    let busy = false;

    const ISBN_RE = /^97[89]\d{10}$/;

    // Envoie un événement de diagnostic au serveur (visible dans ses logs)
    function report(event, detail) {
        try {
            fetch('api/client-log', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ event, detail: String(detail ?? '') }),
                keepalive: true
            }).catch(() => {});
        } catch (e) { /* ignoré */ }
    }

    async function cameraPermissionState() {
        try {
            const p = await navigator.permissions.query({ name: 'camera' });
            return p.state;
        } catch (e) {
            return 'inconnu';
        }
    }

    window.addEventListener('error', (e) => report('js-error', e.message + ' @' + e.lineno));
    window.addEventListener('unhandledrejection', (e) => report('js-rejection', e.reason && (e.reason.name + ': ' + e.reason.message)));

    (async () => {
        report('page-load', 'origin=' + location.origin + ' secure=' + window.isSecureContext
            + ' mediaDevices=' + !!navigator.mediaDevices + ' permission=' + await cameraPermissionState());
    })();

    const cameraAvailable = window.isSecureContext && navigator.mediaDevices && navigator.mediaDevices.getUserMedia;
    if (!cameraAvailable) {
        liveSection.hidden = true;
        insecureWarning.hidden = false;
        // Diagnostic pour comprendre pourquoi la caméra est indisponible
        const ua = navigator.userAgent;
        const browser = /SamsungBrowser/.test(ua) ? 'Samsung Internet'
            : /Firefox|FxiOS/.test(ua) ? 'Firefox'
            : /EdgA|EdgiOS|Edg\//.test(ua) ? 'Edge'
            : /OPR|Opera/.test(ua) ? 'Opera'
            : /; wv\)|FBAN|FBAV|Instagram|WhatsApp/.test(ua) ? "Navigateur intégré d'une appli"
            : /CriOS|Chrome/.test(ua) ? 'Chrome'
            : /Safari/.test(ua) ? 'Safari' : 'inconnu';
        const diag = document.createElement('small');
        diag.className = 'diag';
        diag.textContent = 'Diagnostic — NAVIGATEUR : ' + browser
            + ' | adresse : ' + location.origin
            + ' | contexte sécurisé : ' + (window.isSecureContext ? 'oui' : 'non')
            + ' | mediaDevices : ' + (navigator.mediaDevices ? 'oui' : 'non')
            + ' | navigateur : ' + navigator.userAgent;
        insecureWarning.append(document.createElement('br'), diag);
    }

    function setStatus(text) {
        statusEl.textContent = text || '';
    }

    function el(tag, attrs = {}, ...children) {
        const node = document.createElement(tag);
        for (const [k, v] of Object.entries(attrs)) {
            if (k === 'class') node.className = v;
            else if (k.startsWith('on')) node.addEventListener(k.slice(2), v);
            else node.setAttribute(k, v);
        }
        for (const c of children) node.append(c);
        return node;
    }

    // --- Caméra en direct ---------------------------------------------------
    // Demande le flux caméra : caméra arrière d'abord, puis n'importe quelle caméra si refusé par contrainte
    async function openStream() {
        const attempts = [
            { video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } }, audio: false },
            { video: { facingMode: 'environment' }, audio: false },
            { video: true, audio: false }
        ];
        let lastError;
        for (const constraints of attempts) {
            try {
                return await navigator.mediaDevices.getUserMedia(constraints);
            } catch (e) {
                lastError = e;
                report('getUserMedia-fail', e.name + ': ' + e.message + ' | ' + JSON.stringify(constraints));
                // Un refus d'autorisation ne changera pas avec d'autres contraintes
                if (e.name === 'NotAllowedError' || e.name === 'SecurityError') break;
            }
        }
        throw lastError;
    }

    async function startCamera() {
        resultEl.replaceChildren();
        setStatus('Ouverture de la caméra…');
        report('start-click', 'permission=' + await cameraPermissionState());

        let stream;
        try {
            stream = await openStream();
        } catch (e) {
            stopCamera();
            report('camera-error', (e && e.name) + ': ' + (e && e.message) + ' | permission=' + await cameraPermissionState());
            if (e && (e.name === 'NotAllowedError' || e.name === 'SecurityError')) {
                setStatus("Accès à la caméra refusé (" + e.name + "). Vérifiez : 1) l'icône à gauche de l'adresse → "
                    + "Autorisations → Appareil photo → Autoriser ; 2) Paramètres Android → Applications → Chrome → "
                    + "Autorisations → Appareil photo → Autoriser. En attendant, utilisez « Prendre une photo ».");
                document.querySelector('.file-btn').classList.add('highlight');
            } else if (e && e.name === 'NotFoundError') {
                setStatus('Aucune caméra trouvée sur cet appareil.');
            } else if (e && e.name === 'NotReadableError') {
                setStatus("La caméra est déjà utilisée par une autre application : fermez-la puis réessayez.");
            } else {
                setStatus("Impossible d'ouvrir la caméra : " + (e && (e.name + ' ' + e.message)));
            }
            return;
        }

        const track = stream.getVideoTracks()[0];
        report('camera-ok', (track && track.label) + ' ' + JSON.stringify(track && track.getSettings ? track.getSettings() : {}));

        video.setAttribute('autoplay', '');
        video.setAttribute('playsinline', '');
        video.muted = true;
        scanning = true;
        try {
            controls = await reader.decodeFromStream(stream, video, (result) => {
                if (!result || busy || !scanning) return;
                const text = result.getText();
                report('barcode', text);
                if (ISBN_RE.test(text)) {
                    stopCamera();
                    if (navigator.vibrate) navigator.vibrate(80);
                    lookup(text);
                }
            });
        } catch (e) {
            scanning = false;
            stream.getTracks().forEach(t => t.stop());
            report('video-play-error', (e && e.name) + ': ' + (e && e.message));
            setStatus("La caméra s'est ouverte mais la vidéo ne démarre pas : " + (e && (e.name + ' ' + e.message)));
            return;
        }
        if (!scanning) {
            // Livre détecté dès la première image, avant que controls soit disponible : on coupe la caméra
            controls.stop();
            controls = null;
            return;
        }
        startBtn.hidden = true;
        stopBtn.hidden = false;
        setStatus('Visez le code-barres ISBN…');

        // Vérifie au bout de 2 s que la vidéo affiche bien quelque chose
        setTimeout(() => {
            const info = 'video=' + video.videoWidth + 'x' + video.videoHeight + ' paused=' + video.paused
                + ' readyState=' + video.readyState + ' track=' + (track && track.readyState) + ' muted=' + (track && track.muted);
            report('video-check', info);
            if (controls && video.videoWidth === 0) {
                setStatus("La caméra est ouverte mais n'envoie pas d'image. Arrêtez puis redémarrez la caméra, "
                    + "ou fermez les autres applis qui l'utilisent.");
            }
        }, 2000);
    }

    function stopCamera() {
        scanning = false;
        if (controls) {
            controls.stop();
            controls = null;
        }
        startBtn.hidden = false;
        stopBtn.hidden = true;
    }

    startBtn.addEventListener('click', startCamera);
    stopBtn.addEventListener('click', () => { stopCamera(); setStatus(''); });

    // --- Photo ----------------------------------------------------------------
    photoInput.addEventListener('change', async () => {
        const file = photoInput.files && photoInput.files[0];
        if (!file) return;
        stopCamera();
        resultEl.replaceChildren();
        setStatus('Lecture du code-barres sur la photo…');
        const url = URL.createObjectURL(file);
        try {
            const result = await reader.decodeFromImageUrl(url);
            const text = result.getText();
            if (ISBN_RE.test(text)) {
                lookup(text);
            } else {
                setStatus('Code lu (' + text + "), mais ce n'est pas un ISBN. Visez le code-barres qui commence par 978/979.");
            }
        } catch (e) {
            setStatus("Aucun code-barres lisible sur la photo. Rapprochez-vous et évitez les reflets.");
        } finally {
            URL.revokeObjectURL(url);
            photoInput.value = '';
        }
    });

    // --- Saisie manuelle ------------------------------------------------------
    manualForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const value = manualIsbn.value.trim();
        if (value) {
            stopCamera();
            lookup(value);
        }
    });

    // --- Recherche et marquage ------------------------------------------------
    async function lookup(isbn) {
        busy = true;
        resultEl.replaceChildren();
        setStatus('ISBN ' + isbn + ' : recherche du livre…');
        try {
            const res = await fetch('api/scan', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ isbn })
            });
            const data = await res.json();
            if (!res.ok) throw new Error(data.message || ('Erreur ' + res.status));
            renderResult(data);
        } catch (e) {
            setStatus('Erreur : ' + e.message);
            resultEl.replaceChildren(againButton());
        } finally {
            busy = false;
        }
    }

    function renderResult(data) {
        setStatus('ISBN ' + data.isbn);
        const card = el('div', { class: 'scan-result' });

        if (data.detectedTitle) {
            card.append(el('p', { class: 'muted' }, 'Livre détecté : ', el('strong', {}, data.detectedTitle)));
        }
        if (data.message) {
            card.append(el('p', {}, data.message));
        }
        for (const c of data.candidates || []) {
            card.append(candidateRow(c));
        }
        if (['NOT_FOUND', 'NOT_IN_CATALOG'].includes(data.status)) {
            card.append(el('p', {}, el('a', { href: 'books?status=unread' }, 'Choisir le livre dans la liste →')));
        }
        card.append(againButton());
        resultEl.replaceChildren(card);
    }

    function candidateRow(c) {
        const title = el('a', { href: 'books/' + c.id }, c.title);
        const row = el('div', { class: 'candidate' },
            el('div', {}, title, ' ', el('span', { class: 'muted' }, c.year ? '(' + c.year + ')' : '')));

        if (c.read) {
            row.append(el('span', { class: 'read-badge' }, '✓ Déjà lu'));
        } else {
            const btn = el('button', { type: 'button' }, '✓ Marquer comme lu');
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                try {
                    const res = await fetch('api/books/' + c.id + '/read', { method: 'POST' });
                    if (!res.ok) throw new Error('Erreur ' + res.status);
                    btn.replaceWith(el('span', { class: 'read-badge' }, '✓ Ajouté à mes lectures'));
                    if (navigator.vibrate) navigator.vibrate([40, 40, 40]);
                } catch (e) {
                    btn.disabled = false;
                    setStatus("Impossible d'enregistrer : " + e.message);
                }
            });
            row.append(btn);
        }
        return row;
    }

    function againButton() {
        const btn = el('button', { type: 'button', class: 'btn-secondary' }, '📷 Scanner un autre livre');
        btn.addEventListener('click', () => {
            resultEl.replaceChildren();
            setStatus('');
            if (cameraAvailable) startCamera();
        });
        return btn;
    }
})();
