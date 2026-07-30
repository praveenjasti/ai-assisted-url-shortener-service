module "app_stack" {
  source = "../../modules/app_stack"

  aws_region      = var.aws_region
  application_name = var.application_name
  environment     = "prod"
  name_prefix     = "${var.application_name}-prod"

  vpc_cidr              = "10.30.0.0/16"
  az_count              = 2
  alb_ingress_cidrs     = ["0.0.0.0/0"]
  container_port        = 8080
  alb_health_check_path = "/actuator/health"

  ecr_repository_name      = "${var.application_name}-prod"
  ecr_image_tag_mutability = "IMMUTABLE"
  ecr_untagged_expire_days = 30
  image_tag                = var.image_tag

  ecs_task_cpu                  = 1024
  ecs_task_memory               = 2048
  ecs_desired_count             = 2
  ecs_min_count                 = 2
  ecs_max_count                 = 8
  ecs_cpu_target_utilization    = 60
  ecs_memory_target_utilization = 70

  db_engine_version        = "16.3"
  db_instance_class        = "db.t4g.medium"
  db_allocated_storage     = 100
  db_name                  = "url_shortener"
  db_username              = "urladmin"
  db_multi_az              = true
  db_backup_retention_days = 14
  db_backup_window         = "03:00-04:00"
  db_maintenance_window    = "sun:04:00-sun:05:00"

  container_environment = var.container_environment
  container_secret_arns = var.container_secret_arns
  additional_secret_arns = values(var.container_secret_arns)
  log_retention_days    = 30

  tags = {
    CostCenter = "engineering"
    Owner      = "platform-team"
  }
}
