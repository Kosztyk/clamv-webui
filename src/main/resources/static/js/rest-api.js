/* External REST API UI. Authenticated same-origin proxy only; no external API keys in the browser. */
(() => {
  const initialized = new WeakMap();
  const text = (el, value) => { if (el) el.textContent = value == null || value === '' ? '—' : String(value); };
  const element = (tag, value, className) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (value !== undefined) text(node, value);
    return node;
  };
  // Delegate once so detached reports do not retain their tables and file details.
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') refreshReports();
  });
  function refreshReports() {
    for (const selector of ['[data-rest-summary]', '[data-rest-jobs]']) {
      document.querySelectorAll(selector).forEach(root => initialized.get(root)?.());
    }
  }
  function csrf() {
    const name = document.querySelector('meta[name="_csrf_header"]')?.content;
    const token = document.querySelector('meta[name="_csrf"]')?.content;
    return name && token ? {[name]:token} : {};
  }
  async function request(path, opts={}) {
    const response = await fetch(path, {
      credentials:'same-origin', cache:'no-store', ...opts,
      headers:{'Accept':'application/json',...(opts.headers||{})}
    });
    let data;
    try {data = await response.json();} catch {throw new Error('Invalid REST response (HTTP '+response.status+')');}
    if (!response.ok) throw new Error(data.message || data.error || data.detail || 'HTTP '+response.status);
    if (data?.success === false) throw new Error(data.message || data.error || 'External API rejected the request');
    return data;
  }
  function unwrap(value) {
    for (let i=0;i<6 && value && typeof value==='object' && !Array.isArray(value) && value.data!==undefined;i++) value=value.data;
    return value;
  }
  function first(object,...keys) {
    for(const key of keys) if(object && object[key] !== undefined && object[key] !== null) return object[key];
    return '';
  }
  function records(raw) {
    let value=raw;
    for(let depth=0;depth<6;depth++) {
      if(Array.isArray(value)) return value;
      if(!value || typeof value!=='object') break;
      const next=['jobs','history','items','records','results','entries','scans','data'].map(k=>value[k]).find(v=>v && typeof v==='object');
      if (!next) break;
      value=next;
    }
    return null;
  }
  function deepStat(object,names,depth=0) {
    if (!object || typeof object!=='object' || depth>5) return undefined;
    for(const [k,v] of Object.entries(object)) {
      if(names.some(n=>k.toLowerCase().replace(/[^a-z0-9]/g,'')===n.toLowerCase().replace(/[^a-z0-9]/g,'')) && (typeof v==='number'||typeof v==='string')) return v;
    }
    for(const [k,v] of Object.entries(object)) {
      if(v && typeof v==='object' && !['files','jobs','results','history'].includes(k)) {
        const found=deepStat(v,names,depth+1);if(found!==undefined)return found;
      }
    }
    return undefined;
  }
  function humanBytes(value){if(value === undefined || value === '')return value;const n=Number(value);if(!Number.isFinite(n))return value;const units=['B','KiB','MiB','GiB','TiB'];let size=n,index=0;while(Math.abs(size)>=1024&&index<units.length-1){size/=1024;index++;}return (index?size.toFixed(1):String(size))+' '+units[index];}
  function metric(root,name,value) {
    const card=element('div',undefined,'metric');card.append(element('span',name),element('strong',value===undefined?'—':value));root.append(card);
  }
  function renderSummary(root,data) {
    const state=root.querySelector('[data-rest-status]');
    const container=root.querySelector('[data-rest-metrics]');
    container?.replaceChildren();
    if (data.configured===false) {text(state,data.message||'External API is not configured');return;}
    const stats=unwrap(data.stats||data);text(state,'Connected · external REST API');
    if(!container)return;
    metric(container,'Files scanned',deepStat(stats,['files_scanned','total_files_scanned','filesScanned','scanned_files']));
    metric(container,'Detections',deepStat(stats,['infected_files','total_infected_files','files_infected','infectedFiles','detections']));
    metric(container,'Failed jobs',deepStat(stats,['failed_jobs','jobs_failed','total_failed_jobs']));
    metric(container,'Bytes scanned',humanBytes(deepStat(stats,['bytes_scanned','total_bytes_scanned','bytesScanned'])));
    const queue=stats?.queue||stats?.queues||{};
    metric(container,'Queued',(first(queue,'queued','pending','waiting') !== '' ? first(queue,'queued','pending','waiting') : deepStat(stats,['queued_jobs','jobs_queued'])));
    metric(container,'Running',(first(queue,'running','active') !== '' ? first(queue,'running','active') : deepStat(stats,['running_jobs','jobs_running'])));
    text(root.querySelector('[data-rest-retention]'),stats?.retention?.description||'Statistics from the external REST API');
    text(root.querySelector('[data-rest-raw]'),JSON.stringify(stats,null,2));
  }
  function bindSummaries() {document.querySelectorAll('[data-rest-summary]').forEach(root=>{
    if(initialized.has(root))return;
    let active=false,lastReload=0,loading=false;
    async function reload(){if(loading)return;loading=true;lastReload=Date.now();
      try {const data=await request('/rest-monitor/summary');renderSummary(root,data);
        const stats=unwrap(data.stats||data);
        const pending=Number(first(stats?.queue||{},'queued','pending','waiting'))||0;
        const running=Number(first(stats?.queue||{},'running','active'))||0;
        active=pending>0||running>0;
      }catch(e){text(root.querySelector('[data-rest-status]'),e.message);active=false;}
      finally{loading=false;}
    }
    reload();const timer=setInterval(()=>{if(!root.isConnected){clearInterval(timer);return;}
      if(document.visibilityState==='hidden')return;
      if(Date.now()-lastReload >= (active?10000:30000))reload();
    },10000);
    initialized.set(root, reload);
    root.addEventListener('clamav:rest-refresh',()=>{if(document.visibilityState!=='hidden')reload();});
  });}
  function filtersFor(form) {
    const query=new URLSearchParams();
    if(form) new FormData(form).forEach((v,k)=>{
      if(!v || (k==='view'))return;
      if((k==='from'||k==='to') && String(v).includes('T')) {
        const date=new Date(v);if(!isNaN(date.getTime()))v=date.toISOString();
      }
      query.set(k,String(v));
    });
    return query;
  }
  function status(job){return String(first(job,'status','state')||'unknown').toLowerCase();}
  function jobId(job){return String(first(job,'id','job_id','jobId')||'');}
  function jobFiles(job) {
    for (const key of ['files','file_results','fileResults','results','scan_results']) {
      const files=records(job?.[key]);
      if(files?.length) return files;
    }
    return [];
  }
  // Old monitor responses and individual files can lack the server-computed outcome.
  // Never let a legacy parent label suppress explicit detection evidence.
  const positive = /^(infected|detected|virus|virus[_ -]found|malware|malware[_ -]found|found)$/i;
  const failed = /^(failed|failure|error|cancelled|canceled|aborted|timeout|timed[_ -]?out|partial)$/i;
  function detected(item) {
    return [item,item?.result].some(value => value && (
      positive.test(status(value).trim()) || positive.test(String(value.verdict||'').trim()) ||
      (typeof value.result==='string' && positive.test(value.result.trim())) ||
      value.infected===true || value.isInfected===true || Number(value.infected_count)>0 ||
      Number(value.infectedCount)>0 || (Array.isArray(value.viruses) && value.viruses.length)));
  }
  function verdict(job, file=false) {
    const outcome=!file && job.monitorOutcome;
    if(outcome?.detected) return 'infected';
    if(outcome?.kind) return String(outcome.kind).toLowerCase();
    const files=file ? [] : jobFiles(job);
    if(detected(job) || files.some(detected)) return 'infected';
    if(failed.test(status(job).trim()) || files.some(f=>failed.test(status(f).trim()))) return 'failed';
    return job.verdict || (typeof job.result==='string' ? job.result : job.result?.verdict) || '';
  }
  function finished(job) {
    if(typeof job.monitorOutcome?.finished==='boolean') return job.monitorOutcome.finished;
    const state=status(job).trim();
    return failed.test(state) || positive.test(state) ||
      /^(completed?|finished|done|success|succeeded|clean|ok|not[_ -]infected|not[_ -]detected|no[_ -]virus[_ -]found)$/i.test(state);
  }
  function fileCount(job, ...keys) {
    const count = first(job,...keys);
    return count === '' ? first(job.progress,...keys) : count;
  }
  function formatTime(value){if(!value)return '—';const date=new Date(value);return isNaN(date.getTime())?String(value):date.toLocaleString(document.documentElement.lang || 'en');}
  function renderFiles(target, raw) {
    const data=unwrap(raw);const source=data?.job||data;
    const files=jobFiles(source);
    if(!files.length) return false;
    const title=element('h4','Files and scan results');target.append(title);
    const table=element('table',undefined,'rest-jobs-table');
    const head=element('tr');['File','Verdict','Detection','Error'].forEach(name=>head.append(element('th',name)));
    const thead=element('thead');thead.append(head);table.append(thead);
    const body=element('tbody');
    files.forEach(file=>{
      const row=element('tr');
      const names = first(file.result,'viruses','signatures') || first(file,'viruses','virus','virus_name','signature','detection','detected');
      [first(file,'filename','file_name','name','path'),verdict(file,true) || first(file,'status'),
       Array.isArray(names) ? names.join(', ') : names, first(file,'error','message')]
       .forEach(value=>{
         const cell=element('td',value);
         cell.setAttribute('data-i18n-ignore','');
         row.append(cell);
       });
      body.append(row);
    });table.append(body);target.append(table);return true;
  }
  function showJob(target, raw) {
    const job=unwrap(raw);const value=job?.job||job;
    target.replaceChildren();target.hidden=false;
    const header=element('div',undefined,'rest-detail-header');
    header.append(element('h3','Job '+(jobId(value)||'details')));
    const pill=element('span',status(value), 'rest-job-status');header.append(pill);target.append(header);
    const count=fileCount(value,'completed_files','files_completed','completedFiles');
    const description=element('p',`Status: ${status(value)} · Verdict: ${verdict(value) || (finished(value) ? 'unknown' : 'pending')} · Completed files: ${count === '' ? '—' : count}`);
    target.append(description);
    const files=renderFiles(target,value);
    if(!files) {const rawBox=element('details');rawBox.append(element('summary','Full job details'),element('pre',JSON.stringify(value,null,2)));target.append(rawBox);}
    return value;
  }
  function bindJobs() {document.querySelectorAll('[data-rest-jobs]').forEach(root=>{
    if(initialized.has(root))return;
    let page=1, total=0;const limit=Number(root.dataset.pageSize)||25;
    const form=root.querySelector('[data-rest-filters]');
    const msg=root.querySelector('[data-rest-jobs-message]');const table=root.querySelector('[data-rest-job-table]');
    const pageLabel=root.querySelector('[data-rest-page]');const detail=root.querySelector('[data-rest-detail]');
    let refreshing=false, reloadPending=false, activeJobs=false, lastLoad=0, selectedJob=0;
    const result=root.querySelector('[data-rest-analytics]');
    const reportStatus=root.querySelector('[data-rest-report-status]');
    let filters, route, reportGeneration=0;
    function applyFilters() {
      filters=filtersFor(form);
      route=form?.querySelector('[name=view]')?.value==='history'?'/rest-monitor/history':'/rest-monitor/jobs';
      page=1;
      reportGeneration++;
      result?.replaceChildren();
      reportStatus?.replaceChildren();
    }
    applyFilters();
    async function detailFor(id,preview){
      if(!detail)return;
      const selection = ++selectedJob;
      detail.hidden=true;
      try {
        const value=await request('/rest-monitor/jobs/'+encodeURIComponent(id));
        if(selection!==selectedJob)return;
        showJob(detail,value);
        const actions=element('div',undefined,'rest-actions');
        for(const [label,suffix] of [['Progress','progress'],['Webhook','webhook']]) {
          const btn=element('button',label,'btn btn-outline-light btn-sm');btn.type='button';btn.addEventListener('click',async()=>{
            try{const data=await request('/rest-monitor/jobs/'+encodeURIComponent(id)+'/'+suffix);const pre=element('pre',JSON.stringify(data,null,2));if(selection===selectedJob)detail.append(pre);}
            catch(e){if(selection===selectedJob)detail.append(element('p',e.message,'rest-error'));}
          });actions.append(btn);
        }
        const retry=element('button','Retry webhook','btn btn-outline-light btn-sm');retry.type='button';
        retry.addEventListener('click',async()=>{
          try{await request('/rest-monitor/jobs/'+encodeURIComponent(id)+'/webhook/retry',{method:'POST',headers:csrf()});if(selection===selectedJob)detail.append(element('p','Webhook retry accepted'));}
          catch(e){if(selection===selectedJob)detail.append(element('p',e.message,'rest-error'));}
        });actions.append(retry);detail.append(actions);
      }catch(e){if(selection!==selectedJob)return;showJob(detail,preview||{id});detail.append(element('p','Unable to load details: '+e.message,'rest-error'));}
    }
    async function load(silent=false){
      if(!silent){
        selectedJob++;
        if(detail)detail.hidden=true;
        text(msg,'Loading API jobs…');
      }
      if(refreshing){if(!silent)reloadPending=true;return;}
      refreshing=true;
      lastLoad=Date.now();
      try{
        const query=new URLSearchParams(filters);
        query.set('page',String(page));
        query.set('page_size',String(limit));
        const data=await request(route+'?'+query);
        if(reloadPending || !root.isConnected)return;
        const list=records(data);
        if(!list) throw new Error('REST API returned an unrecognized history format; no data was discarded');
        total=Number(data.total ?? list.length);
        activeJobs=list.some(job=>!finished(job));
        msg?.classList.remove?.('rest-error');
        table?.replaceChildren();
        let message=list.length ? `Showing ${(page-1)*limit+1}–${(page-1)*limit+list.length} of ${total} jobs` : 'No matching API jobs';
        if(data.limited || data.truncated) {
          const seen=data.upstream_returned;
          const all=data.upstream_total;
          message += ' · Partial results';
          if(seen!=null && all!=null && all>seen) message += ` · Received ${seen} of ${all} upstream jobs before filtering`;
          else message += ' · Upstream pagination or the local report limit applies';
        }
        text(msg,message);
        text(pageLabel,`Page ${page} · ${total} jobs`);
        if(!table)return;
        const scroll=element('div',undefined,'rest-table-scroll');const t=element('table',undefined,'rest-jobs-table');
        const thead=element('thead'),heads=element('tr');
        ['Job ID','Created','Status','Verdict','Files','Request ID'].forEach(h=>heads.append(element('th',h)));thead.append(heads);t.append(thead);
        const tbody=element('tbody');
        list.forEach(job=>{
          const row=element('tr');const id=jobId(job);const cell=element('td');
          const btn=element('button',id||'Details','rest-job-link');btn.type='button';
          btn.addEventListener('click',()=>detailFor(id,job));cell.append(btn);row.append(cell);
          const progress=fileCount(job,'files_completed','completed_files','completedFiles');
          const all=fileCount(job,'files_total','total_files','totalFiles');
          [formatTime(first(job,'created_at','createdAt','created','submittedAt')),status(job),
            verdict(job)||'—',
            all!==''?`${progress||0}/${all}`:progress,first(job,'request_id','requestId')]
          .forEach(v=>row.append(element('td',v)));
          tbody.append(row);
        });t.append(tbody);scroll.append(t);table.append(scroll);
      }catch(e){if(!reloadPending){text(msg,e.message);msg?.classList.add('rest-error');}}
      finally{
        refreshing=false;
        if(reloadPending && root.isConnected){reloadPending=false;load();}
      }
    }
    root.addEventListener('clamav:rest-refresh',()=>load(true));
    form?.addEventListener('submit',e=>{e.preventDefault();applyFilters();load();});
    root.querySelector('[data-rest-prev]')?.addEventListener('click',()=>{if(page>1){page--;load();}});
    root.querySelector('[data-rest-next]')?.addEventListener('click',()=>{if(page*limit<total){page++;load();}});
    function coverage(included,total,partial) {
      const known=total!=null && total!=='unknown';
      const counts=known ? included+' of '+total : included;
      return counts+' jobs'+(partial ? ' · Partial report' : '');
    }
    async function report(format) {
      const generation=++reportGeneration;
      const current=()=>generation===reportGeneration && root.isConnected;
      text(reportStatus,format ? 'Preparing download…' : 'Generating analytics…');
      if(!format)result?.replaceChildren();
      try {
        const params=new URLSearchParams(filters);
        params.set('detail','files');
        params.set('format',format || 'json');
        const path='/rest-monitor/export?'+params;
        let summary, blob;
        if(format==='csv') {
          const response=await fetch(path,{credentials:'same-origin',cache:'no-store',headers:{Accept:'text/csv'}});
          if(!response.ok || !response.headers.get('Content-Type')?.toLowerCase().startsWith('text/csv'))
            throw new Error('CSV export unavailable. Check your session and try again.');
          const header=key=>response.headers.get('X-Report-'+key);
          summary=coverage(header('Included-Jobs'),header('Matching-Retained-Jobs'),header('Truncated')==='true');
          blob=await response.blob();
        } else {
          const data=await request(path);
          if(!current())return;
          summary=coverage(data.included_jobs,data.matching_retained_jobs,data.truncated);
          if(!format) {
            text(reportStatus,'Analyzed '+summary);
            for(const [label,key] of [['Clean','clean_jobs'],['Infected','infected_jobs'],['Failed','failed_jobs'],['Pending','pending_jobs'],['Unknown','unknown_jobs'],['Files scanned','files_scanned'],['Infected files','infected_files']])
              metric(result,label,data[key]);
            for(const day of data.daily || [])metric(result,day.date+' UTC',day.total);
            for(const threat of data.threats || [])metric(result,threat.signature,threat.files);
            return;
          }
          blob=new Blob([JSON.stringify(data)],{type:'application/json'});
        }
        if(!current())return;
        const link=element('a');
        link.href=URL.createObjectURL(blob);
        link.download='clamav-api-report.'+format;
        link.click();
        setTimeout(()=>URL.revokeObjectURL(link.href),30000);
        text(reportStatus,'Exported '+summary);
      }catch(e){if(current())text(reportStatus,e.message);}
    }
    root.querySelector('[data-rest-analyze]')?.addEventListener('click',()=>report());
    root.querySelectorAll('[data-rest-export]').forEach(btn=>btn.addEventListener('click',()=>report(btn.dataset.restExport)));
    load();const timer=setInterval(()=>{if(!root.isConnected){clearInterval(timer);return;}
      if(document.visibilityState==='hidden')return;
      if(Date.now()-lastLoad >= (activeJobs?5000:30000))load(true);
    },5000);
    initialized.set(root, () => load(true));
  });}
  function bindUploads() {document.querySelectorAll('form[data-rest-upload]').forEach(async form=>{
    if(initialized.has(form))return;initialized.set(form, null);
    const state=form.parentElement?.querySelector('[data-rest-upload-status]');const hooks=form.querySelector('[data-rest-webhooks]');
    const outcome=element('div',undefined,'rest-upload-outcome');state?.after(outcome);
    // Webhook discovery must never delay binding the upload form.
    request('/rest-monitor/webhooks').then(hooksData=>{
      (records(hooksData)||[]).forEach(item=>{const id=first(item,'id','webhook_id','webhookId');if(!id)return;
        const option=element('option',first(item,'name','label')||id);option.value=id;hooks?.append(option);
      });}).catch(()=>{ /* Webhook discovery is optional. */ });
    let poll=null, generation=0;
    form.addEventListener('submit',async event=>{
      event.preventDefault();const files=form.querySelector('input[type="file"]');if(!files?.files.length){text(state,'Choose a file first');return;}
      const submission=++generation;
      clearTimeout(poll);state?.classList.remove('rest-error');outcome.replaceChildren();text(state,'Uploading files to external REST API…');
      const submit=form.querySelector('[type="submit"]');if(submit)submit.disabled=true;
      try{
        const raw=await request('/rest-monitor/upload',{method:'POST',body:new FormData(form),headers:csrf()});
        const job=unwrap(raw);const id=jobId(job);
        if(!id) {text(state,'Upload accepted, but the API did not return a job ID. Inspect acknowledgement below.');outcome.append(element('pre',JSON.stringify(raw,null,2)));return;}
        text(state,'Scan queued · Job '+id);
        const result=element('div',undefined,'rest-detail');outcome.append(result);
        const link=element('a','Open API Reports','btn btn-outline-light btn-sm');link.href='/api-reports';outcome.append(link);
        const deadline=Date.now()+30*60*1000;
        const current=()=>submission===generation && form.isConnected;
        const pollJob=async()=>{
          if(!current())return;
          if(Date.now()>=deadline){text(state,'Polling stopped after 30 minutes. Check job '+id+' in API Reports.');return;}
          try {
            const detail=unwrap(await request('/rest-monitor/jobs/'+encodeURIComponent(id)));
            if(!current())return;
            const record=showJob(result,detail);
            if(finished(record)){
              text(state,'Scan finished · '+status(record)+' · '+(verdict(record)||'See file results below'));
              refreshReports();
              return;
            }
            text(state,'Job '+id+' · '+status(record));
          }catch(e){if(current())text(state,'Job '+id+' · Status unavailable: '+e.message);}
          if(current())poll=setTimeout(pollJob,2500);
        };
        refreshReports();
        pollJob();
        files.value='';
      }catch(e){text(state,'Scan submission failed: '+e.message);state?.classList.add('rest-error');}
      finally{if(submit)submit.disabled=false;}
    });
  });}
  function init(){bindSummaries();bindJobs();bindUploads();}
  document.addEventListener('DOMContentLoaded',init);
  document.addEventListener('clamav:page-ready',init);
})();
