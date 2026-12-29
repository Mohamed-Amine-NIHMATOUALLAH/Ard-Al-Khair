const header = document.getElementById('ard-site-header');
const footer = document.getElementById('ard-site-footer');

if (header && footer) {
  document.body.prepend(header);
  document.body.append(footer);
  document.body.classList.add('ard-account-layout');
  header.hidden = false;
}

const registration = document.querySelector('#kc-registration a');
const recovery = [...document.querySelectorAll('#kc-form-login a')]
  .find(link => new URL(link.href).pathname.endsWith('/reset-credentials'));

if (recovery) {
  if (registration) {
    const links = document.getElementById('kc-registration');
    links.replaceChildren(registration, recovery);
    links.classList.add('ard-account-links');
  } else {
    const submit = document.getElementById('kc-form-buttons');
    submit?.after(recovery);
    recovery.classList.add('ard-recovery-link');
  }
  recovery.removeAttribute('tabindex');
  registration?.removeAttribute('tabindex');
}
