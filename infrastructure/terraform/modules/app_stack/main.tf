module "network" {
  source = "../network"

  name_prefix = var.name_prefix
  vpc_cidr    = var.vpc_cidr
  az_count    = var.az_count
  tags        = local.common_tags
}

module "security" {
  source = "../security"

  name_prefix       = var.name_prefix
  vpc_id            = module.network.vpc_id
  container_port    = var.container_port
  alb_ingress_cidrs = var.alb_ingress_cidrs
  tags              = local.common_tags
}

module "ecr" {
  source = "../ecr"

  repository_name      = var.ecr_repository_name
  image_tag_mutability = var.ecr_image_tag_mutability
  untagged_expire_days = var.ecr_untagged_expire_days
  tags                 = local.common_tags
}

module "alb" {
  source = "../alb"

  name_prefix           = var.name_prefix
  vpc_id                = module.network.vpc_id
  public_subnet_ids     = module.network.public_subnet_ids
  alb_security_group_id = module.security.alb_security_group_id
  container_port        = var.container_port
  health_check_path     = var.alb_health_check_path
  deletion_protection   = var.environment == "prod"
  tags                  = local.common_tags
}

module "rds" {
  source = "../rds"

  name_prefix            = var.name_prefix
  private_subnet_ids     = module.network.private_subnet_ids
  rds_security_group_id  = module.security.rds_security_group_id
  engine_version         = var.db_engine_version
  instance_class         = var.db_instance_class
  allocated_storage      = var.db_allocated_storage
  db_name                = var.db_name
  db_username            = var.db_username
  multi_az               = var.db_multi_az
  backup_retention_days  = var.db_backup_retention_days
  backup_window          = var.db_backup_window
  maintenance_window     = var.db_maintenance_window
  deletion_protection    = var.environment == "prod"
  skip_final_snapshot    = var.environment != "prod"
  tags                   = local.common_tags
}

module "ecs_service" {
  source = "../ecs_service"

  name_prefix                = var.name_prefix
  aws_region                 = var.aws_region
  private_subnet_ids         = module.network.private_subnet_ids
  ecs_security_group_id      = module.security.ecs_security_group_id
  target_group_arn           = module.alb.target_group_arn
  ecr_repository_url         = module.ecr.repository_url
  image_tag                  = var.image_tag
  task_cpu                   = var.ecs_task_cpu
  task_memory                = var.ecs_task_memory
  container_port             = var.container_port
  desired_count              = var.ecs_desired_count
  min_count                  = var.ecs_min_count
  max_count                  = var.ecs_max_count
  cpu_target_utilization     = var.ecs_cpu_target_utilization
  memory_target_utilization  = var.ecs_memory_target_utilization
  spring_profile             = var.environment
  db_endpoint                = module.rds.endpoint
  db_port                    = module.rds.port
  db_name                    = module.rds.database_name
  db_username                = module.rds.master_username
  db_password_secret_arn     = module.rds.master_user_secret_arn
  container_environment      = var.container_environment
  container_secret_arns      = var.container_secret_arns
  additional_secret_arns     = var.additional_secret_arns
  log_retention_days         = var.log_retention_days
  tags                       = local.common_tags
}
