(function () {
  'use strict';

  var data = window.CLEARPLAY || { catalog: [], selected: null };
  var catalog = data.catalog || [];
  var stateSel = document.getElementById('state');
  var districtSel = document.getElementById('district');
  var groundSel = document.getElementById('ground');

  function unique(list) {
    return list.filter(function (v, i) { return list.indexOf(v) === i; });
  }

  function fill(select, options, selected) {
    select.innerHTML = '';
    options.forEach(function (o) {
      var el = document.createElement('option');
      el.value = o.value;
      el.textContent = o.label;
      if (o.value === selected) { el.selected = true; }
      select.appendChild(el);
    });
  }

  function fillDistricts(selectedDistrict, selectedGround) {
    var districts = unique(catalog.filter(function (g) { return g.state === stateSel.value; })
      .map(function (g) { return g.district; }));
    fill(districtSel, districts.map(function (d) { return { value: d, label: d }; }), selectedDistrict);
    fillGrounds(selectedGround);
  }

  function fillGrounds(selectedGround) {
    var grounds = catalog.filter(function (g) {
      return g.state === stateSel.value && g.district === districtSel.value;
    });
    fill(groundSel, grounds.map(function (g) { return { value: g.id, label: g.name }; }), selectedGround);
  }

  if (stateSel && catalog.length) {
    var current = catalog.filter(function (g) { return g.id === data.selected; })[0] || catalog[0];
    var states = unique(catalog.map(function (g) { return g.state; }));
    fill(stateSel, states.map(function (s) { return { value: s, label: s }; }), current.state);
    fillDistricts(current.district, current.id);
    stateSel.addEventListener('change', function () { fillDistricts(null, null); });
    districtSel.addEventListener('change', function () { fillGrounds(null); });
  }

  var status = document.getElementById('aws-status');
  document.querySelectorAll('[data-aws]').forEach(function (button) {
    button.addEventListener('click', function () {
      if (!status) { return; }
      status.className = '';
      status.textContent = 'Working...';
      button.disabled = true;
      fetch('/api/aws/' + button.dataset.aws + window.location.search, { method: 'POST' })
        .then(function (response) {
          return response.json().then(function (body) { return { ok: response.ok, body: body }; });
        })
        .then(function (result) {
          status.className = result.ok ? 'ok' : 'err';
          status.textContent = result.body.message || 'Done.';
        })
        .catch(function () {
          status.className = 'err';
          status.textContent = 'Could not reach the server. Is the app still running?';
        })
        .finally(function () { button.disabled = false; });
    });
  });
})();
