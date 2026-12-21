(function () {
  "use strict";

  const STORAGE_KEY = "palaia_diathiki_proofread_v1";
  const THEME_KEY = "color-scheme";
  const PAGE_SIZE = 25;

  const CATEGORY_LABELS = {
    ocr_typo: "Τυπογραφικό / OCR",
    spacing_split: "Κενά μέσα σε λέξη",
    spacing_glued: "Κολλημένες λέξεις",
    latin_char: "Λατινικοί χαρακτήρες",
    mixed_case: "Κεφαλαία / Πεζά",
    sigma_error: "Σφάλμα σίγμα (σ/ς)",
    duplicate_word: "Διπλή λέξη",
    punctuation_symbol: "Στίξη / Σύμβολα",
    truncation: "Ελλιπές / κενό κείμενο",
  };

  const FIELD_LABELS = {
    intro: "Εισαγωγή",
    lxx: "Ο΄ (Εβδομήκοντα)",
    kol: "Κολιτσάρας",
    trem: "Τρεμπέλας",
  };

  /** @type {Array<any>} */
  let allIssues = [];
  /** @type {Map<string, any>} */
  let issuesById = new Map();
  /** @type {Record<string, {decision: "yes"|"no"|"other", custom_fix?: string}>} */
  let answers = {};
  /** @type {Array<any>} */
  let filteredIssues = [];
  let currentPage = 1;

  // DOM refs
  const metaColorScheme = document.querySelector('meta[name="color-scheme"]');
  const themeButtons = document.querySelectorAll(".theme-btn");
  const progressEl = document.getElementById("progress-el");
  const saveIndicator = document.getElementById("save-indicator");
  const statAnswered = document.getElementById("stat-answered");
  const statYes = document.getElementById("stat-yes");
  const statNo = document.getElementById("stat-no");
  const statOther = document.getElementById("stat-other");
  const statPending = document.getElementById("stat-pending");

  const filterBook = document.getElementById("filter-book");
  const filterField = document.getElementById("filter-field");
  const filterCategory = document.getElementById("filter-category");
  const filterConfidence = document.getElementById("filter-confidence");
  const filterStatus = document.getElementById("filter-status");
  const filterQuery = document.getElementById("filter-query");

  const nextUnansweredBtn = document.getElementById("next-unanswered-btn");
  const approvePageHighBtn = document.getElementById("approve-page-high-btn");
  const clearFiltersBtn = document.getElementById("clear-filters-btn");
  const resultsSummary = document.getElementById("results-summary");
  const statusBanner = document.getElementById("status-banner");
  const issuesList = document.getElementById("issues-list");

  const paginationTop = document.getElementById("pagination-top");
  const paginationBottom = document.getElementById("pagination-bottom");
  const pageInfoTop = document.getElementById("page-info-top");
  const pageInfoBottom = document.getElementById("page-info-bottom");

  const exportDialog = document.getElementById("export-dialog");
  const openExportBtn = document.getElementById("open-export-btn");
  const closeExportBtn = document.getElementById("close-export-btn");
  const exportSummaryGrid = document.getElementById("export-summary-grid");
  const incompleteOtherWarning = document.getElementById("incomplete-other-warning");
  const incompleteOtherText = document.getElementById("incomplete-other-text");
  const jumpIncompleteOtherBtn = document.getElementById("jump-incomplete-other-btn");
  const downloadJsonBtn = document.getElementById("download-json-btn");
  const copyJsonBtn = document.getElementById("copy-json-btn");
  const exportFeedback = document.getElementById("export-feedback");
  const importJsonInput = document.getElementById("import-json-input");
  const resetAllBtn = document.getElementById("reset-all-btn");

  function normGreek(s) {
    return (s || "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase()
      .replace(/ς/g, "σ");
  }

  function loadAnswers() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return {};
      const parsed = JSON.parse(raw);
      return parsed && typeof parsed === "object" ? parsed : {};
    } catch {
      return {};
    }
  }

  function persistAnswers(msg) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(answers));
      if (saveIndicator) {
        saveIndicator.textContent = msg || "Αποθηκεύτηκε τοπικά";
      }
    } catch {
      if (saveIndicator) {
        saveIndicator.textContent = "Αδυναμία τοπικής αποθήκευσης";
      }
    }
  }

  function applyTheme(value) {
    const allowed = value === "light" || value === "dark" || value === "light dark" ? value : "light dark";
    if (metaColorScheme) {
      metaColorScheme.setAttribute("content", allowed);
    }
    try {
      localStorage.setItem(THEME_KEY, allowed);
    } catch {}
    themeButtons.forEach((btn) => {
      btn.setAttribute("aria-pressed", btn.dataset.theme === allowed ? "true" : "false");
    });
  }

  function initThemeControls() {
    let saved = "light dark";
    try {
      const v = localStorage.getItem(THEME_KEY);
      if (v === "light" || v === "dark" || v === "light dark") saved = v;
    } catch {}
    applyTheme(saved);
    themeButtons.forEach((btn) => {
      btn.addEventListener("click", () => applyTheme(btn.dataset.theme));
    });
  }

  function computeCounts() {
    let yes = 0;
    let no = 0;
    let other = 0;
    let otherEmpty = 0;
    for (const issue of allIssues) {
      const ans = answers[issue.id];
      if (!ans) continue;
      if (ans.decision === "yes") yes++;
      else if (ans.decision === "no") no++;
      else if (ans.decision === "other") {
        other++;
        if (!ans.custom_fix || !ans.custom_fix.trim()) otherEmpty++;
      }
    }
    const answered = yes + no + other;
    const total = allIssues.length;
    const pending = total - answered;
    return { total, answered, yes, no, other, otherEmpty, pending };
  }

  function updateStatsUI() {
    const c = computeCounts();
    statAnswered.textContent = `${c.answered}/${c.total}`;
    statYes.textContent = String(c.yes);
    statNo.textContent = String(c.no);
    statOther.textContent = String(c.other);
    statPending.textContent = String(c.pending);
    progressEl.max = Math.max(1, c.total);
    progressEl.value = c.answered;
    progressEl.setAttribute("aria-valuetext", `${c.answered} από ${c.total} απαντημένα`);
  }

  function populateFilterDropdowns() {
    // Books in canonical order
    const seenBooks = new Map();
    for (const it of allIssues) {
      if (!seenBooks.has(it.book_id)) {
        seenBooks.set(it.book_id, { title: it.book_title, count: 0 });
      }
      seenBooks.get(it.book_id).count++;
    }
    for (const [id, info] of seenBooks.entries()) {
      const opt = document.createElement("option");
      opt.value = String(id);
      opt.textContent = `${info.title} (${info.count})`;
      filterBook.appendChild(opt);
    }

    // Categories with counts
    const catCounts = new Map();
    for (const it of allIssues) {
      catCounts.set(it.category, (catCounts.get(it.category) || 0) + 1);
    }
    const sortedCats = Array.from(catCounts.entries()).sort((a, b) => b[1] - a[1]);
    for (const [cat, count] of sortedCats) {
      const opt = document.createElement("option");
      opt.value = cat;
      opt.textContent = `${CATEGORY_LABELS[cat] || cat} (${count})`;
      filterCategory.appendChild(opt);
    }
  }

  function formatLocation(issue) {
    if (issue.field === "intro") {
      return `${issue.book_title} · Εισαγωγή`;
    }
    return `${issue.book_title} ${issue.chapter}:${issue.verse}`;
  }

  function applyFilters(resetPage = true) {
    const bookVal = filterBook.value;
    const fieldVal = filterField.value;
    const catVal = filterCategory.value;
    const confVal = filterConfidence.value;
    const statusVal = filterStatus.value;
    const qNorm = normGreek(filterQuery.value.trim());

    filteredIssues = allIssues.filter((it) => {
      if (bookVal && String(it.book_id) !== bookVal && !(it.book_ids || []).map(String).includes(bookVal)) {
        return false;
      }
      if (fieldVal && it.field !== fieldVal) return false;
      if (catVal && it.category !== catVal) return false;
      if (confVal && it.confidence !== confVal) return false;

      const ans = answers[it.id];
      if (statusVal === "unanswered" && ans) return false;
      if (statusVal === "answered" && !ans) return false;
      if (statusVal === "yes" && (!ans || ans.decision !== "yes")) return false;
      if (statusVal === "no" && (!ans || ans.decision !== "no")) return false;
      if (statusVal === "other" && (!ans || ans.decision !== "other")) return false;
      if (statusVal === "other_empty" && (!ans || ans.decision !== "other" || (ans.custom_fix || "").trim())) {
        return false;
      }

      if (qNorm) {
        const hay = normGreek(
          `${it.id} ${it.book_title} ${it.chapter}:${it.verse} ${it.original} ${it.proposed} ${it.reason} ${it.excerpt}`
        );
        if (!hay.includes(qNorm)) return false;
      }
      return true;
    });

    if (resetPage) currentPage = 1;
    const totalPages = Math.max(1, Math.ceil(filteredIssues.length / PAGE_SIZE));
    if (currentPage > totalPages) currentPage = totalPages;

    renderPage();
  }

  function buildExcerptNode(issue) {
    const div = document.createElement("div");
    div.className = "excerpt-box";
    const ex = issue.excerpt || "";
    const ms = issue.match_start;
    const me = issue.match_end;
    if (issue.original && ms >= 0 && me <= ex.length && ms < me) {
      div.appendChild(document.createTextNode(ex.slice(0, ms)));
      const mark = document.createElement("mark");
      mark.className = "err-highlight";
      mark.textContent = ex.slice(ms, me);
      div.appendChild(mark);
      div.appendChild(document.createTextNode(ex.slice(me)));
    } else {
      div.textContent = ex;
    }
    return div;
  }

  function updatePreviewNode(previewEl, issue, ans) {
    if (!ans || ans.decision === "no") {
      previewEl.hidden = true;
      previewEl.textContent = "";
      return;
    }
    const replacement =
      ans.decision === "yes"
        ? issue.proposed
        : (ans.custom_fix || "").trim();
    if (!replacement) {
      previewEl.hidden = true;
      previewEl.textContent = "";
      return;
    }
    previewEl.textContent = "";
    const lbl = document.createElement("span");
    lbl.className = "preview-label";
    lbl.textContent = "Μετά τη διόρθωση:";
    previewEl.appendChild(lbl);

    const ex = issue.excerpt || "";
    const ms = issue.match_start;
    const me = issue.match_end;
    if (issue.original && ms >= 0 && me <= ex.length && ms < me) {
      previewEl.appendChild(document.createTextNode(ex.slice(0, ms)));
      const ins = document.createElement("ins");
      ins.textContent = replacement;
      previewEl.appendChild(ins);
      previewEl.appendChild(document.createTextNode(ex.slice(me)));
    } else {
      const ins = document.createElement("ins");
      ins.textContent = replacement;
      previewEl.appendChild(ins);
    }
    previewEl.hidden = false;
  }

  function buildIssueCard(issue) {
    const ans = answers[issue.id] || null;
    const card = document.createElement("article");
    card.className = "issue-card";
    card.dataset.issueId = issue.id;
    if (ans) card.classList.add(`answered-${ans.decision}`);

    // Meta row
    const meta = document.createElement("div");
    meta.className = "card-meta";

    const loc = document.createElement("span");
    loc.className = "loc-badge";
    loc.textContent = formatLocation(issue);
    meta.appendChild(loc);

    if (issue.field !== "intro") {
      const fieldChip = document.createElement("span");
      fieldChip.className = "chip chip-field";
      fieldChip.textContent = FIELD_LABELS[issue.field] || issue.field_label;
      meta.appendChild(fieldChip);
    }

    const catChip = document.createElement("span");
    catChip.className = "chip";
    catChip.textContent = CATEGORY_LABELS[issue.category] || issue.category;
    meta.appendChild(catChip);

    const confChip = document.createElement("span");
    confChip.className = `chip ${issue.confidence === "high" ? "chip-high" : "chip-medium"}`;
    confChip.textContent = issue.confidence === "high" ? "Υψηλή βεβαιότητα" : "Μέτρια βεβαιότητα";
    meta.appendChild(confChip);

    const idChip = document.createElement("span");
    idChip.className = "chip chip-id";
    idChip.textContent = issue.id;
    meta.appendChild(idChip);

    card.appendChild(meta);

    // Diff + reason
    const diffBox = document.createElement("div");
    diffBox.className = "diff-box";

    const diffLine = document.createElement("div");
    diffLine.className = "diff-line";
    const delEl = document.createElement("del");
    delEl.textContent = issue.original || "(κενό)";
    const arrow = document.createElement("span");
    arrow.className = "diff-arrow";
    arrow.textContent = "→";
    const insEl = document.createElement("ins");
    insEl.textContent = issue.proposed;
    diffLine.append(delEl, arrow, insEl);
    diffBox.appendChild(diffLine);

    const reasonEl = document.createElement("p");
    reasonEl.className = "reason-text";
    reasonEl.textContent = issue.reason;
    diffBox.appendChild(reasonEl);

    card.appendChild(diffBox);

    // Context excerpt
    card.appendChild(buildExcerptNode(issue));

    // Live preview when Yes or non-empty Other selected
    const previewEl = document.createElement("div");
    previewEl.className = "preview-box";
    updatePreviewNode(previewEl, issue, ans);
    card.appendChild(previewEl);

    // Parallel comparison (Ο΄ -> Κολιτσάρας -> Τρεμπέλας)
    if (issue.parallel && issue.field !== "intro") {
      const details = document.createElement("details");
      details.className = "parallel-box";
      const summary = document.createElement("summary");
      summary.textContent = "Σύγκριση με Ο΄, Κολιτσάρα και Τρεμπέλα";
      details.appendChild(summary);

      const list = document.createElement("div");
      list.className = "parallel-list";
      for (const [fk, flabel] of [
        ["lxx", "Ο΄:"],
        ["kol", "Κολιτσάρας:"],
        ["trem", "Τρεμπέλας:"],
      ]) {
        const pItem = document.createElement("div");
        pItem.className = "parallel-item";
        const st = document.createElement("strong");
        st.textContent = flabel;
        pItem.appendChild(st);
        const txt = (issue.parallel[fk] || "").trim();
        pItem.appendChild(document.createTextNode(txt || "(κενό)"));
        list.appendChild(pItem);
      }
      details.appendChild(list);
      card.appendChild(details);
    }

    // Accessible 3-option radio fieldset
    const fieldset = document.createElement("fieldset");
    fieldset.className = "decision-fieldset";
    const legend = document.createElement("legend");
    legend.className = "visually-hidden";
    legend.textContent = `Απόφαση για ${issue.id} (${formatLocation(issue)})`;
    fieldset.appendChild(legend);

    const optionsWrap = document.createElement("div");
    optionsWrap.className = "decision-options";

    const customWrap = document.createElement("div");
    customWrap.className = "custom-fix-wrap";
    customWrap.hidden = !(ans && ans.decision === "other");

    const customInputId = `custom-${issue.id}`;
    const customLabel = document.createElement("label");
    customLabel.htmlFor = customInputId;
    customLabel.textContent = issue.original
      ? `Δική σου διόρθωση (αντικαθιστά το «${issue.original}»):`
      : "Δικό σου κείμενο / σημείωση:";

    const customControls = document.createElement("div");
    customControls.className = "custom-fix-controls";

    const customInput = document.createElement("input");
    customInput.id = customInputId;
    customInput.type = "text";
    customInput.className = "custom-fix-input";
    customInput.placeholder = "Γράψε την αλλαγή που θέλεις…";
    customInput.value = ans && ans.decision === "other" ? (ans.custom_fix || "") : "";

    const copyPropBtn = document.createElement("button");
    copyPropBtn.type = "button";
    copyPropBtn.className = "btn btn-secondary";
    copyPropBtn.textContent = "Χρήση πρότασης";
    copyPropBtn.addEventListener("click", () => {
      customInput.value = issue.proposed;
      answers[issue.id] = { decision: "other", custom_fix: issue.proposed };
      persistAnswers(`Αποθηκεύτηκε (${issue.id})`);
      updateStatsUI();
      updatePreviewNode(previewEl, issue, answers[issue.id]);
      customInput.focus();
    });

    customInput.addEventListener("input", () => {
      answers[issue.id] = { decision: "other", custom_fix: customInput.value };
      persistAnswers(`Αποθηκεύτηκε (${issue.id})`);
      updateStatsUI();
      updatePreviewNode(previewEl, issue, answers[issue.id]);
    });

    customControls.append(customInput, copyPropBtn);
    customWrap.append(customLabel, customControls);

    const footerRow = document.createElement("div");
    footerRow.className = "card-footer-row";
    const undoBtn = document.createElement("button");
    undoBtn.type = "button";
    undoBtn.className = "btn btn-ghost btn-undo";
    undoBtn.textContent = "Αναίρεση επιλογής";
    undoBtn.hidden = !ans;

    const radioGroupName = `decision-${issue.id}`;
    const choices = [
      { value: "yes", title: "Ναι", desc: "Κάνε την προτεινόμενη αλλαγή", cls: "opt-yes" },
      { value: "no", title: "Όχι", desc: "Μην κάνεις αλλαγή", cls: "opt-no" },
      { value: "other", title: "Άλλο", desc: "Κάνε την αλλαγή που θα γράψω", cls: "opt-other" },
    ];

    /** @type {Array<HTMLInputElement>} */
    const radios = [];

    for (const ch of choices) {
      const label = document.createElement("label");
      label.className = `radio-card ${ch.cls}`;
      const input = document.createElement("input");
      input.type = "radio";
      input.name = radioGroupName;
      input.value = ch.value;
      input.checked = Boolean(ans && ans.decision === ch.value);
      radios.push(input);

      input.addEventListener("change", () => {
        if (!input.checked) return;
        card.classList.remove("answered-yes", "answered-no", "answered-other");
        card.classList.add(`answered-${ch.value}`);
        undoBtn.hidden = false;

        if (ch.value === "other") {
          const prevFix = answers[issue.id] && answers[issue.id].custom_fix ? answers[issue.id].custom_fix : customInput.value;
          answers[issue.id] = { decision: "other", custom_fix: prevFix || "" };
          customWrap.hidden = false;
          customInput.value = prevFix || "";
          setTimeout(() => customInput.focus(), 0);
        } else {
          answers[issue.id] = { decision: ch.value };
          customWrap.hidden = true;
        }
        persistAnswers(`Αποθηκεύτηκε (${issue.id})`);
        updateStatsUI();
        updatePreviewNode(previewEl, issue, answers[issue.id]);
      });

      const body = document.createElement("span");
      body.className = "radio-card-body";
      const t = document.createElement("span");
      t.className = "radio-card-title";
      t.textContent = ch.title;
      const d = document.createElement("span");
      d.className = "radio-card-desc";
      d.textContent = ch.desc;
      body.append(t, d);

      label.append(input, body);
      optionsWrap.appendChild(label);
    }

    undoBtn.addEventListener("click", () => {
      delete answers[issue.id];
      radios.forEach((r) => (r.checked = false));
      card.classList.remove("answered-yes", "answered-no", "answered-other");
      customWrap.hidden = true;
      undoBtn.hidden = true;
      persistAnswers(`Αναιρέθηκε (${issue.id})`);
      updateStatsUI();
      updatePreviewNode(previewEl, issue, null);
    });

    footerRow.appendChild(undoBtn);
    fieldset.append(optionsWrap, customWrap);
    card.append(fieldset, footerRow);
    return card;
  }

  function renderPage() {
    const total = filteredIssues.length;
    const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));
    const startIdx = (currentPage - 1) * PAGE_SIZE;
    const slice = filteredIssues.slice(startIdx, startIdx + PAGE_SIZE);

    resultsSummary.textContent = total === allIssues.length
      ? `${total} ευρήματα συνολικά`
      : `${total} από ${allIssues.length} ευρήματα`;

    statusBanner.textContent = "";
    issuesList.textContent = "";

    if (slice.length === 0) {
      const empty = document.createElement("div");
      empty.className = "empty-state";
      empty.textContent = "Δεν βρέθηκαν ευρήματα με αυτά τα φίλτρα.";
      issuesList.appendChild(empty);
      paginationTop.hidden = true;
      paginationBottom.hidden = true;
      return;
    }

    const frag = document.createDocumentFragment();
    for (const issue of slice) {
      frag.appendChild(buildIssueCard(issue));
    }
    issuesList.appendChild(frag);

    const pageText = `Σελίδα ${currentPage} από ${totalPages} (${startIdx + 1}–${startIdx + slice.length} από ${total})`;
    pageInfoTop.textContent = pageText;
    pageInfoBottom.textContent = pageText;
    const showNav = totalPages > 1;
    paginationTop.hidden = !showNav;
    paginationBottom.hidden = !showNav;

    document.querySelectorAll('[data-page-action="prev"]').forEach((b) => {
      b.disabled = currentPage <= 1;
    });
    document.querySelectorAll('[data-page-action="next"]').forEach((b) => {
      b.disabled = currentPage >= totalPages;
    });
  }

  function goToPage(p, scrollTop = true) {
    const totalPages = Math.max(1, Math.ceil(filteredIssues.length / PAGE_SIZE));
    currentPage = Math.min(Math.max(1, p), totalPages);
    renderPage();
    if (scrollTop) {
      issuesList.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }

  function jumpToNextUnanswered() {
    const idx = filteredIssues.findIndex((it) => !answers[it.id]);
    if (idx === -1) {
      statusBanner.textContent = "Όλα τα ευρήματα στα τρέχοντα φίλτρα έχουν απαντηθεί!";
      return;
    }
    const targetPage = Math.floor(idx / PAGE_SIZE) + 1;
    goToPage(targetPage, false);
    const targetId = filteredIssues[idx].id;
    requestAnimationFrame(() => {
      const card = issuesList.querySelector(`[data-issue-id="${targetId}"]`);
      if (card) {
        card.scrollIntoView({ behavior: "smooth", block: "center" });
        const firstRadio = card.querySelector('input[type="radio"]');
        if (firstRadio) firstRadio.focus({ preventScroll: true });
      }
    });
  }

  function approvePageHighConfidence() {
    const startIdx = (currentPage - 1) * PAGE_SIZE;
    const slice = filteredIssues.slice(startIdx, startIdx + PAGE_SIZE);
    let updated = 0;
    for (const it of slice) {
      if (!answers[it.id] && it.confidence === "high") {
        answers[it.id] = { decision: "yes" };
        updated++;
      }
    }
    if (updated === 0) {
      statusBanner.textContent = "Δεν υπάρχουν αναπάντητα ευρήματα υψηλής βεβαιότητας σε αυτή τη σελίδα.";
      return;
    }
    persistAnswers(`Εγκρίθηκαν ${updated} ευρήματα`);
    updateStatsUI();
    renderPage();
    statusBanner.textContent = `Εγκρίθηκαν με «Ναι» ${updated} αναπάντητα ευρήματα υψηλής βεβαιότητας σε αυτή τη σελίδα.`;
  }

  function buildExportPayload() {
    const counts = computeCounts();
    const outAnswers = [];
    for (const it of allIssues) {
      const ans = answers[it.id];
      if (!ans) continue;
      outAnswers.push({
        id: it.id,
        book_id: it.book_id,
        book_ids: it.book_ids,
        chapter: it.chapter,
        verse: it.verse,
        field: it.field,
        original: it.original,
        proposed: it.proposed,
        full_offset: it.full_offset,
        decision: ans.decision,
        custom_fix: ans.decision === "other" ? (ans.custom_fix || "").trim() : "",
      });
    }
    return {
      version: 1,
      exported_at: new Date().toISOString(),
      total_issues: allIssues.length,
      summary: {
        answered: counts.answered,
        yes: counts.yes,
        no: counts.no,
        other: counts.other,
        other_empty: counts.otherEmpty,
        pending: counts.pending,
      },
      answers: outAnswers,
    };
  }

  function openExportDialog() {
    const c = computeCounts();
    exportFeedback.textContent = "";
    exportSummaryGrid.textContent = "";
    const tiles = [
      ["Απαντημένα", `${c.answered} / ${c.total}`],
      ["Ναι (αλλαγή)", String(c.yes)],
      ["Όχι (καμία αλλαγή)", String(c.no)],
      ["Άλλο (δική σου)", String(c.other)],
    ];
    for (const [label, val] of tiles) {
      const t = document.createElement("div");
      t.className = "summary-tile";
      const s = document.createElement("span");
      s.textContent = label;
      const st = document.createElement("strong");
      st.textContent = val;
      t.append(s, st);
      exportSummaryGrid.appendChild(t);
    }

    if (c.otherEmpty > 0) {
      incompleteOtherText.textContent = `Προσοχή: Υπάρχουν ${c.otherEmpty} απαντήσεις «Άλλο» χωρίς συμπληρωμένο κείμενο διόρθωσης.`;
      incompleteOtherWarning.hidden = false;
    } else {
      incompleteOtherWarning.hidden = true;
    }

    exportDialog.showModal();
  }

  function bindEvents() {
    for (const el of [filterBook, filterField, filterCategory, filterConfidence, filterStatus]) {
      el.addEventListener("change", () => applyFilters(true));
    }
    let searchTimer = null;
    filterQuery.addEventListener("input", () => {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(() => applyFilters(true), 120);
    });

    nextUnansweredBtn.addEventListener("click", jumpToNextUnanswered);
    approvePageHighBtn.addEventListener("click", approvePageHighConfidence);
    clearFiltersBtn.addEventListener("click", () => {
      filterBook.value = "";
      filterField.value = "";
      filterCategory.value = "";
      filterConfidence.value = "";
      filterStatus.value = "";
      filterQuery.value = "";
      applyFilters(true);
    });

    document.querySelectorAll('[data-page-action="prev"]').forEach((b) => {
      b.addEventListener("click", () => goToPage(currentPage - 1));
    });
    document.querySelectorAll('[data-page-action="next"]').forEach((b) => {
      b.addEventListener("click", () => goToPage(currentPage + 1));
    });

    openExportBtn.addEventListener("click", openExportDialog);
    closeExportBtn.addEventListener("click", () => exportDialog.close());
    exportDialog.addEventListener("click", (ev) => {
      if (ev.target === exportDialog) exportDialog.close();
    });

    jumpIncompleteOtherBtn.addEventListener("click", () => {
      exportDialog.close();
      filterBook.value = "";
      filterField.value = "";
      filterCategory.value = "";
      filterConfidence.value = "";
      filterQuery.value = "";
      filterStatus.value = "other_empty";
      applyFilters(true);
    });

    downloadJsonBtn.addEventListener("click", () => {
      const payload = buildExportPayload();
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "apantiseis-palaia-diathiki.json";
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      exportFeedback.textContent = `Έγινε λήψη (${payload.summary.answered} απαντήσεις).`;
    });

    copyJsonBtn.addEventListener("click", async () => {
      const payload = buildExportPayload();
      const jsonStr = JSON.stringify(payload, null, 2);
      try {
        await navigator.clipboard.writeText(jsonStr);
        exportFeedback.textContent = `Αντιγράφηκε στο πρόχειρο (${payload.summary.answered} απαντήσεις).`;
      } catch {
        exportFeedback.textContent = "Δεν επιτράπηκε η αντιγραφή. Χρησιμοποίησε «Λήψη JSON».";
      }
    });

    importJsonInput.addEventListener("change", async () => {
      const file = importJsonInput.files && importJsonInput.files[0];
      if (!file) return;
      try {
        const text = await file.text();
        const data = JSON.parse(text);
        if (!data || !Array.isArray(data.answers)) {
          throw new Error("Invalid format");
        }
        let imported = 0;
        for (const row of data.answers) {
          if (!row || !row.id || !issuesById.has(row.id)) continue;
          if (!["yes", "no", "other"].includes(row.decision)) continue;
          answers[row.id] =
            row.decision === "other"
              ? { decision: "other", custom_fix: String(row.custom_fix || "") }
              : { decision: row.decision };
          imported++;
        }
        persistAnswers(`Εισήχθησαν ${imported} απαντήσεις`);
        updateStatsUI();
        applyFilters(false);
        exportFeedback.textContent = `Επαναφέρθηκαν ${imported} απαντήσεις από το αρχείο.`;
        openExportDialog();
      } catch {
        exportFeedback.textContent = "Αποτυχία ανάγνωσης JSON. Βεβαιώσου ότι είναι έγκυρο αρχείο εξαγωγής.";
      } finally {
        importJsonInput.value = "";
      }
    });

    resetAllBtn.addEventListener("click", () => {
      const ok = window.confirm("Σίγουρα θέλεις να διαγράψεις όλες τις αποθηκευμένες απαντήσεις;");
      if (!ok) return;
      answers = {};
      persistAnswers("Διαγράφηκαν όλες οι απαντήσεις");
      updateStatsUI();
      applyFilters(true);
      openExportDialog();
      exportFeedback.textContent = "Όλες οι απαντήσεις διαγράφηκαν.";
    });
  }

  async function init() {
    initThemeControls();
    answers = loadAnswers();
    bindEvents();

    try {
      const res = await fetch("issues.json", { cache: "no-store" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      allIssues = Array.isArray(data.issues) ? data.issues : [];
      issuesById = new Map(allIssues.map((it) => [it.id, it]));

      populateFilterDropdowns();
      updateStatsUI();
      applyFilters(true);
    } catch (err) {
      statusBanner.textContent = "Δεν ήταν δυνατή η φόρτωση του αρχείου ευρημάτων (issues.json).";
      resultsSummary.textContent = "Σφάλμα φόρτωσης";
      console.error(err);
    }
  }

  init();
})();
