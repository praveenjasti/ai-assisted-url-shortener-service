module "app_stack" {
  source = "../../modules/app_stack"

  aws_region   = var.aws_region
  application_name = var.application_name
  environment  = "dev"
  name_prefix  = "${var.application_name}-dev"

  vpc_cidr           = "10.20.0.0/16"
  az_count           = 2
  alb_ingress_cidrs  = ["0.0.0.0/0"]
  container_port     = 8080
  alb_health_check_path = "/actuator/health"

  ecr_repository_name      = "${var.application_name}-dev"
  ecr_image_tag_mutability = "MUTABLE"
  ecr_untagged_expire_days = 14
  image_tag                = var.image_tag

  ecs_task_cpu                = 512
  ecs_task_memory             = 1024
  ecs_desired_count           = 1
  ecs_min_count               = 1
  ecs_max_count               = 3
  ecs_cpu_target_utilization  = 60
  ecs_memory_target_utilization = 70

  db_engine_version        = "16.3"
  db_instance_class        = "db.t4g.micro"
  db_allocated_storage     = 20
  db_name                  = "url_shortener"
  db_username              = "urladmin"
  db_multi_az              = false
  db_backup_retention_days = 7
  db_backup_window         = "04:00-05:00"
  db_maintenance_window    = "sun:05:00-sun:06:00"

  container_environment = var.container_environment
  container_secret_arns = var.container_secret_arns
  additional_secret_arns = values(var.container_secret_arns)
  log_retention_days    = 14

  tags = {
    CostCenter = "engineering"
    Owner      = "platform-team"
  }
}
