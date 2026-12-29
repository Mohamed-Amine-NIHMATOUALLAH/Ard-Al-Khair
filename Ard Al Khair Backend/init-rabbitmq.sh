#!/bin/bash
# Script d'initialisation de RabbitMQ local

export PATH="/opt/homebrew/opt/rabbitmq/sbin:$PATH"

echo "🐰 Initialisation de RabbitMQ..."

# Attendre que RabbitMQ soit prêt
echo "⏳ Attente du démarrage de RabbitMQ..."
sleep 5

# Créer le vhost
rabbitmqctl add_vhost /ard-irrigation 2>&1 || echo "⚠️  vhost /ard-irrigation existe déjà"

# Créer l'utilisateur
rabbitmqctl add_user ard_irrigation local-rabbit-pass 2>&1 || echo "⚠️  utilisateur ard_irrigation existe déjà"

# Mettre à jour le mot de passe (au cas où l'utilisateur existe déjà)
rabbitmqctl change_password ard_irrigation local-rabbit-pass 2>&1

# Définir les permissions
rabbitmqctl set_permissions -p /ard-irrigation ard_irrigation ".*" ".*" ".*"

# Définir l'utilisateur comme administrateur
rabbitmqctl set_user_tags ard_irrigation administrator

# Activer le plugin de management (interface web)
rabbitmq-plugins enable rabbitmq_management 2>&1 || echo "⚠️  plugin management déjà activé"

echo ""
echo "✅ RabbitMQ initialisé avec succès!"
echo ""
echo "📊 Configuration:"
echo "  - Virtual Host: /ard-irrigation"
echo "  - Utilisateur: ard_irrigation"
echo "  - Mot de passe: local-rabbit-pass"
echo "  - Interface Management: http://localhost:15672"
echo "  - Connexion AMQP: localhost:5672"
