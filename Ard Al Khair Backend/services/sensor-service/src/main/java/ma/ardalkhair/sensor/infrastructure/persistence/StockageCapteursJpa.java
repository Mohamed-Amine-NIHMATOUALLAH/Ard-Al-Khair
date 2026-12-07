package ma.ardalkhair.sensor.infrastructure.persistence;
import java.util.*; import ma.ardalkhair.sensor.application.port.out.StockageCapteurs; import ma.ardalkhair.sensor.domain.model.*; import org.springframework.stereotype.Repository; import org.springframework.transaction.annotation.Transactional;
@Repository @Transactional(readOnly=true) class StockageCapteursJpa implements StockageCapteurs {
 private final CapteurRepository capteurs; private final MesureRepository mesures;
 StockageCapteursJpa(CapteurRepository capteurs,MesureRepository mesures){this.capteurs=capteurs;this.mesures=mesures;}
 @Override @Transactional public Capteur enregistrer(Capteur c){CapteurEntity e=capteurs.findByIdAndProprietaire(c.id(),c.proprietaire()).orElseGet(CapteurEntity::new);e.id=c.id();e.proprietaire=c.proprietaire();e.parcelleId=c.parcelleId();e.name=c.nom();e.type=c.type();e.unite=c.unite();e.active=c.actif();e.creeLe=c.creeLe();e.modifieLe=c.modifieLe();return domaine(capteurs.saveAndFlush(e));}
 public List<Capteur> lister(String p){return capteurs.findAllByProprietaireOrderByCreeLeDesc(p).stream().map(StockageCapteursJpa::domaine).toList();}
 public Optional<Capteur> trouver(UUID id,String p){return capteurs.findByIdAndProprietaire(id,p).map(StockageCapteursJpa::domaine);}
 @Override @Transactional public void supprimer(UUID id,String p){capteurs.deleteByIdAndProprietaire(id,p);mesures.deleteAll(mesures.findAllByCapteurIdOrderByMesureeLeDesc(id));}
 @Override @Transactional public Mesure enregistrerMesure(Mesure m){MesureEntity e=new MesureEntity();e.id=m.id();e.capteurId=m.capteurId();e.valeur=m.valeur();e.mesureeLe=m.mesureeLe();e.creeeLe=m.creeeLe();return mesure(mesures.save(e));}
 public List<Mesure> mesures(UUID id){return mesures.findAllByCapteurIdOrderByMesureeLeDesc(id).stream().map(StockageCapteursJpa::mesure).toList();}
 private static Capteur domaine(CapteurEntity e){return new Capteur(e.id,e.proprietaire,e.parcelleId,e.name,e.type,e.unite,e.active,e.creeLe,e.modifieLe,e.version);}
 private static Mesure mesure(MesureEntity e){return new Mesure(e.id,e.capteurId,e.valeur,e.mesureeLe,e.creeeLe);}
}
