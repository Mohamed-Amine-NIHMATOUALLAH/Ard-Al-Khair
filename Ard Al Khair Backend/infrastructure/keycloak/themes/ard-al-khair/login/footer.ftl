<#macro content>
  <#if client?? && client.clientId == "ard-frontend">
    <#assign site = properties.ardPublicUrl>
    <header class="ard-site-header" id="ard-site-header" hidden>
      <a href="${site}/accueil" aria-label="ARD AL KHAIR">
        <img src="${url.resourcesPath}/img/logo.png" alt="ARD AL KHAIR">
      </a>
      <nav aria-label="${msg("ardNav")}">
        <a href="${site}/accueil">${msg("ardHome")}</a>
        <a href="${site}/aide">${msg("ardHelp")}</a>
        <a href="${site}/a-propos">${msg("ardAbout")}</a>
        <a href="${site}/contact">${msg("ardContact")}</a>
      </nav>
    </header>
    <footer class="ard-site-footer" id="ard-site-footer">
      <span>© ARD AL KHAIR</span>
      <a href="${site}/confidentialite">${msg("ardPrivacy")}</a>
      <a href="${site}/conditions">${msg("ardTerms")}</a>
    </footer>
    <script type="module" src="${url.resourcesPath}/js/ard-layout.js"></script>
  </#if>
</#macro>
