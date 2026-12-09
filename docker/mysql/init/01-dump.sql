-- MySQL dump 10.13  Distrib 8.4.10, for Win64 (x86_64)
--
-- Host: localhost    Database: drone_dispatch
-- ------------------------------------------------------
-- Server version	8.4.10

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `drone_dispatch`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `drone_dispatch` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `drone_dispatch`;

--
-- Table structure for table `admin_users`
--

DROP TABLE IF EXISTS `admin_users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admin_users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(32) NOT NULL COMMENT '登录名 admin/operator',
  `password_hash` varchar(100) NOT NULL COMMENT 'BCrypt 哈希，禁止存明文',
  `real_name` varchar(32) DEFAULT NULL COMMENT '显示名',
  `role` varchar(16) NOT NULL COMMENT 'ADMIN 管理员 / OPERATOR 操作员',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1 启用 0 停用',
  `last_login_at` datetime(3) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理端账号';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `admin_users`
--

LOCK TABLES `admin_users` WRITE;
/*!40000 ALTER TABLE `admin_users` DISABLE KEYS */;
INSERT INTO `admin_users` VALUES (1,'admin','$2a$10$OHOjIrIyirqee2bwPjL.KO80JaaCHsgasyhfEuPY8Ezz4HYKGIc1y','系统管理员','ADMIN',1,'2026-12-07 18:11:10.416','2026-11-09 14:49:08.608','2026-12-07 18:11:10.416');
/*!40000 ALTER TABLE `admin_users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `apply_draft`
--

DROP TABLE IF EXISTS `apply_draft`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apply_draft` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '所属用户 → users.id',
  `payload` mediumtext NOT NULL COMMENT '草稿 JSON（申请单全量状态，含价目快照）',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_draft_user` (`user_id`),
  CONSTRAINT `fk_apply_draft_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2867 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='H5 申请单草稿（每用户一份，登录后跨设备恢复）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `apply_draft`
--

LOCK TABLES `apply_draft` WRITE;
/*!40000 ALTER TABLE `apply_draft` DISABLE KEYS */;
INSERT INTO `apply_draft` VALUES (2792,1067,'{\"step\":2,\"acks\":[{\"v\":\"v1.2\",\"at\":\"2026-11-25 19:46\",\"user\":\"未登录\",\"hash\":\"c1209a0dc1209a0dc1209a0dc1209a0d\",\"clause\":49,\"touch\":\"airspacePenalty\"}],\"wxAcks\":[],\"need\":{\"droneCount\":100,\"duration\":10,\"contentMode\":\"template\",\"screens\":\"mid\",\"dimension\":\"2D\",\"motion\":\"static\",\"matrix\":1,\"addons\":[],\"audience\":200},\"venue\":{\"id\":96,\"city\":\"KM\",\"name\":\"滇池国际会展中心广场\",\"address\":\"昆明市 · 滇池路 148 号\",\"lng\":102.6851,\"lat\":24.9612,\"airspace\":\"controlled\",\"heightM\":150,\"clearRadiusM\":520,\"edgeRatio\":1.6,\"launchAreaM2\":9200,\"projectionMarginM\":34,\"circleOk\":true,\"permit\":\"GRANTED\",\"crowd\":1500,\"power\":\"市电（380V/60A）\",\"distanceToCityKm\":6,\"dailyCapacity\":2,\"slotCapacity\":1,\"maxDronesCap\":1000,\"officialEvalDone\":true,\"usesSpecificFrequency\":true,\"emcComplex\":false,\"border\":false,\"borderDistanceKm\":null,\"airportZone\":true,\"virtual\":false,\"note\":\"机场净空外围，属管制空域；管理方已出具同意证明；初次活动前已由公安机关会同空管、气象、无线电管理等部门完成可行性评估\",\"sourceType\":\"GOV_DOC\",\"sourceRef\":\"昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）\",\"measuredAt\":\"2026-06-15\",\"validUntil\":\"\",\"profileLevel\":2},\"date\":\"\",\"slot\":\"\",\"anchor\":\"flex\",\"judgment\":{\"city\":{\"code\":\"KM\",\"name\":\"昆明\",\"authority\":\"昆明市人民政府\",\"version\":\"昆政发〔2026〕10 号\",\"effective\":\"2026-06-15\",\"prevVersion\":\"昆政发〔2026〕1 号（2026-02-05 公布，已同步停用）\",\"fitRatioEstimate\":0.41,\"ceilingM\":120,\"border\":false,\"source\":\"https://www.km.gov.cn/c/2026-06-17/5090199.shtml\",\"airport\":{\"name\":\"昆明长水国际机场\",\"sideKm\":10,\"outerKm\":20},\"approval\":{\"police\":\"区级公安\",\"largePolice\":\"市级公安\",\"largeDrones\":1000,\"leadDays\":[7,10],\"largeLeadDays\":[10,15]}},\"venue\":{\"id\":96,\"city\":\"KM\",\"name\":\"滇池国际会展中心广场\",\"address\":\"昆明市 · 滇池路 148 号\",\"lng\":102.6851,\"lat\":24.9612,\"airspace\":\"controlled\",\"heightM\":150,\"clearRadiusM\":520,\"edgeRatio\":1.6,\"launchAreaM2\":9200,\"projectionMarginM\":34,\"circleOk\":true,\"permit\":\"GRANTED\",\"crowd\":1500,\"power\":\"市电（380V/60A）\",\"distanceToCityKm\":6,\"dailyCapacity\":2,\"slotCapacity\":1,\"maxDronesCap\":1000,\"officialEvalDone\":true,\"usesSpecificFrequency\":true,\"emcComplex\":false,\"border\":false,\"borderDistanceKm\":null,\"airportZone\":true,\"virtual\":false,\"note\":\"机场净空外围，属管制空域；管理方已出具同意证明；初次活动前已由公安机关会同空管、气象、无线电管理等部门完成可行性评估\",\"sourceType\":\"GOV_DOC\",\"sourceRef\":\"昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）\",\"measuredAt\":\"2026-06-15\",\"validUntil\":\"\",\"profileLevel\":2},\"checks\":[{\"key\":\"airspace\",\"label\":\"空域属性\",\"result\":\"WARN\",\"detail\":\"不在昆明公布的适飞空域范围内，按管制空域申请\",\"basis\":\"昆明市人民政府 · 昆政发〔2026〕10 号（2026-06-15 生效）\"},{\"key\":\"ceiling\",\"label\":\"表演真高\",\"result\":\"WARN\",\"detail\":\"表演真高 150 m 超过适飞空域 120 m 上限，须按管制空域报批（行业实操通常不超过 150 m）\",\"basis\":\"昆政发〔2026〕10 号\"},{\"key\":\"cluster\",\"label\":\"集群飞行\",\"result\":\"WARN\",\"detail\":\"编队表演（投入 100 架，同一时间并行操控）属免申请情形的例外「实施分布式操作或者集群飞行」，必须申请\",\"basis\":\"《条例》第三十一条 / 云南草案第二十二条\"},{\"key\":\"crowd\",\"label\":\"飞越集会人群\",\"result\":\"PASS\",\"detail\":\"预计观众 200 人，未达大型群众性活动门槛\",\"basis\":\"《条例》第三十一条例外 / 大型群众性活动安全管理条例第六条、第十三条\"},{\"key\":\"airport\",\"label\":\"机场净空\",\"result\":\"WARN\",\"detail\":\"位于昆明长水国际机场净空保护区域外围（跑道两侧各 10 km、端外 20 km）\",\"basis\":\"云南草案第六条\"},{\"key\":\"clearance\",\"label\":\"净空中心半径\",\"result\":\"PASS\",\"detail\":\"实测 520 m（要求 ≥ 500 m 内无高压线/高楼/树木）\",\"basis\":\"团体标准（非行政法规）\"},{\"key\":\"edge\",\"label\":\"边缘水平距离\",\"result\":\"PASS\",\"detail\":\"实测 1.6 倍飞行高度（要求 ≥ 1.5 倍）\",\"basis\":\"团体标准（非行政法规）\"},{\"key\":\"area\",\"label\":\"起降面积\",\"result\":\"PASS\",\"detail\":\"实测 9200 m²，本单需 1600 m² 展开面积（要求 ≥ 2 倍即 3200 m²）\",\"basis\":\"团体标准（非行政法规）\"},{\"key\":\"projection\",\"label\":\"画面投射外延\",\"result\":\"PASS\",\"detail\":\"实测 34 m（要求 ≥ 30 m 无人清空）\",\"basis\":\"武汉规范第十四条\"},{\"key\":\"circle\",\"label\":\"圈层防护\",\"result\":\"PASS\",\"detail\":\"已按圈层防护规范布置（隔离区 ≥2 m 硬质、保安 ≥10 m/人；缓冲区 ≥1.5 m 硬质、保安 ≥5 m/人）\",\"basis\":\"武汉规范第十五条\"},{\"key\":\"permit\",\"label\":\"场地许可\",\"result\":\"PASS\",\"detail\":\"已取得场地管理方同意证明（备案内容第七项）\",\"basis\":\"武汉规范第十七条（七）\"},{\"key\":\"surveyJoint\",\"label\":\"联合现场勘查\",\"result\":\"WARN\",\"detail\":\"主、承办单位、活动场地管理单位和公安机关四方联合现场勘查，发现隐患由相应责任单位整改\",\"basis\":\"武汉规范第六条\"},{\"key\":\"officialEval\",\"label\":\"官方可行性评估\",\"result\":\"PASS\",\"detail\":\"该场地已完成初次活动前的可行性评估（二次活动不重做）\",\"basis\":\"武汉规范第十八条\"},{\"key\":\"insurance\",\"label\":\"责任保险\",\"result\":\"WARN\",\"detail\":\"经营性飞行必须投保责任保险（强制项，计入报价，不可选），行业实操要求保额不低于 100 万元\",\"basis\":\"条例第十二条 / 云南草案第二十四条 / 武汉规范第十二条\"},{\"key\":\"qualification\",\"label\":\"承飞方资质\",\"result\":\"PASS\",\"detail\":\"运营合格证（条例第十一条，经营性活动须为营利法人）+ 操控员执照（条例第十六条）+ 实名登记与设备激活（云南草案第二十条，未经实名登记和激活不得使用）\",\"basis\":\"条例第十一条、第十六条 / 云南草案第二十条\"},{\"key\":\"identity\",\"label\":\"身份与资质查验\",\"result\":\"WARN\",\"detail\":\"自然人查验身份证件；企业法人查验营业执照、授权委托书、经办人身份证件。电子签名需第三方认证时，认证机构应当查验申请人身份（电子签名法第二十条）。注意：云南草案第二十七条是培训机构培训档案，第二十八条的台账要求针对租赁业务的承租人，不能引用为表演服务的查验依据\",\"basis\":\"条例第十一条、第十六条 / 云南草案第十九条、第二十条 / 电子签名法第二十条\"},{\"key\":\"radio\",\"label\":\"无线电频率\",\"result\":\"PASS\",\"detail\":\"使用国家无线电管理机构确定的特定频率且取得型号核准的，无需无线电频率使用许可和电台执照\",\"basis\":\"条例第十五条 / 云南草案第十四条\"},{\"key\":\"network\",\"label\":\"网络物理隔离\",\"result\":\"WARN\",\"detail\":\"通信网络、软件系统和硬件设备均不得同互联网链接，保持物理隔离状态\",\"basis\":\"武汉规范第十一条\"},{\"key\":\"emc\",\"label\":\"电磁环境\",\"result\":\"PASS\",\"detail\":\"无强电磁场干扰源\",\"basis\":\"武汉规范第九条\"},{\"key\":\"device\",\"label\":\"设备防水防火\",\"result\":\"WARN\",\"detail\":\"飞行器、电池、地面站、电台、交换机等所有设备须做防水防火处理并配备防火器材\",\"basis\":\"武汉规范第十条\"}],\"conclusion\":\"APPROVAL\",\"maxDrones\":287,\"fee\":{\"factors\":[{\"key\":\"border\",\"label\":\"边境地区或机场净空\",\"amount\":600,\"detail\":\"位于机场净空保护区域\"}],\"raw\":600,\"payable\":600,\"capped\":false,\"cap\":3000,\"evidence\":{\"exclusive\":true,\"proof\":\"已有场地档案（无新增支出，不计费）\",\"industryStandard\":true},\"waived\":{\"condition\":\"合同签署完成 + 签约节点付款\",\"effect\":\"判定费免除，免除部分抵作价款\",\"basis\":\"双方约定优先（民法典第五百六十六条允许按约定处理已履行部分）\"},\"note\":\"判定与审批是两个环节：判定解决「这个场地物理上能不能飞」，审批解决「这块空域这段时间给不给你」。判定费不是政府收费——政务审批环节全程不收费。\"},\"consultReasons\":[{\"key\":\"BORDER\",\"label\":\"边境地区或机场净空\",\"why\":\"需取得有权的空中交通管理机构批准，航测航摄需省人民政府同意\"}],\"conclusionText\":\"可飞 · 需报批（编队表演无免审批路径）\",\"nextAction\":\"转人工咨询 · 由客服创建派单\",\"approval\":{\"level\":\"市级公安\",\"leadDays\":15,\"airspaceLevel\":\"向空中交通管理机构申请活动临时空域使用：飞行管制分区内由负责该分区的机构批准；跨飞行管制区由上级机构批准（条例第二十八条）。区级/市级公安是备案与现场安全监管分工，不是审批层级\",\"window\":[7,10],\"filingDays\":20,\"verifyDays\":7,\"borderNote\":\"\",\"items\":[\"民用无人机飞行活动经营资质证书（运营合格证）\",\"工商营业执照（经营性活动须为营利法人）\",\"承办单位法人、操控人员身份信息和有关证照（操控员执照）\",\"无人机类型、数量、主要性能指标和实名登记信息（UOM 平台激活登记）\",\"第三方责任险证明材料（保额不低于 100 万元）\",\"活动方案（含展现的动静态图文内容）及说明、活动主体安全承诺书、活动安全工作方案和应急预案\",\"活动场地管理部门同意提供活动场地的证明\",\"其他必要信息（电子围栏设置证明、精确航线坐标 WGS-84 度分秒格式、通信联络方法、应急处置程序）\"],\"rhythm\":[\"活动举办前 20 日完成备案（向公安、民航、无线电、文旅、场地管理部门）\",\"各部门自收到备案内容之日起 7 日内核实，核实情况报空中交通管理机构审批\",\"拟飞行前 1 日 12:00 前向空中交通管理机构提出飞行活动申请\",\"前 1 日 21:00 前作出批准或不予批准决定（明确水平、垂直范围和使用时间）\",\"计划起飞 1 小时前报告预计起飞时刻和准备情况，经确认后方可起飞\"],\"note\":\"备案与审批是两个环节；政务审批环节全程不收费，报价中只计代办费、资质审核费与保险费。严禁「空域解禁费」「违规审批费」。\"},\"surveyDays\":0},\"quote\":null,\"consult\":null,\"dispatch\":null,\"contract\":null,\"payment\":null,\"priceSnapshot\":{\"tiers\":[{\"drones\":100,\"price\":18800,\"desc\":\"适合小型告白、生日惊喜\"},{\"drones\":200,\"price\":28800,\"desc\":\"适合婚礼、周年庆典\"},{\"drones\":300,\"price\":38800,\"desc\":\"适合大型求婚、品牌发布\"},{\"drones\":500,\"price\":58800,\"desc\":\"适合企业年会、城市活动\"},{\"drones\":1000,\"price\":98800,\"desc\":\"适合大型节庆、城市级表演\"}],\"durations\":[{\"minutes\":10,\"extra\":0,\"label\":\"10 分钟（标准）\"},{\"minutes\":15,\"extra\":6000,\"label\":\"15 分钟\"},{\"minutes\":20,\"extra\":12000,\"label\":\"20 分钟\"}],\"addons\":[{\"key\":\"music\",\"label\":\"专属音乐编曲\",\"price\":1000},{\"key\":\"narration\",\"label\":\"现场旁白解说\",\"price\":2000},{\"key\":\"aerial\",\"label\":\"双机位航拍记录\",\"price\":3000},{\"key\":\"urgent\",\"label\":\"加急服务（48h 内安排）\",\"price\":8000}]}}','2026-11-25 19:46:02.571','2026-11-25 19:46:07.379'),(2820,1045,'{\"step\":1,\"acks\":[],\"wxAcks\":[],\"need\":{\"droneCount\":100,\"duration\":10,\"contentMode\":\"template\",\"screens\":\"mid\",\"dimension\":\"2D\",\"motion\":\"static\",\"matrix\":1,\"addons\":[],\"audience\":200},\"venue\":{\"id\":96,\"city\":\"KM\",\"name\":\"滇池国际会展中心广场\",\"address\":\"昆明市 · 滇池路 148 号\",\"lng\":102.6851,\"lat\":24.9612,\"airspace\":\"controlled\",\"heightM\":150,\"clearRadiusM\":520,\"edgeRatio\":1.6,\"launchAreaM2\":9200,\"projectionMarginM\":34,\"circleOk\":true,\"permit\":\"GRANTED\",\"crowd\":1500,\"power\":\"市电（380V/60A）\",\"distanceToCityKm\":6,\"dailyCapacity\":2,\"slotCapacity\":1,\"maxDronesCap\":1000,\"officialEvalDone\":true,\"usesSpecificFrequency\":true,\"emcComplex\":false,\"border\":false,\"borderDistanceKm\":null,\"airportZone\":true,\"virtual\":false,\"note\":\"机场净空外围，属管制空域；管理方已出具同意证明；初次活动前已由公安机关会同空管、气象、无线电管理等部门完成可行性评估\",\"sourceType\":\"GOV_DOC\",\"sourceRef\":\"昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）\",\"measuredAt\":\"2026-06-15\",\"validUntil\":\"\",\"profileLevel\":2},\"date\":\"\",\"slot\":\"\",\"anchor\":\"flex\",\"judgment\":null,\"quote\":null,\"consult\":null,\"dispatch\":null,\"contract\":null,\"payment\":null}','2026-12-06 10:24:03.742','2026-12-07 15:09:53.306'),(2856,1038,'{\"step\":1,\"acks\":[],\"wxAcks\":[],\"need\":{\"droneCount\":100,\"duration\":10,\"contentMode\":\"template\",\"screens\":\"mid\",\"dimension\":\"2D\",\"motion\":\"static\",\"matrix\":1,\"addons\":[],\"audience\":200},\"venue\":null,\"date\":\"\",\"slot\":\"\",\"anchor\":\"flex\",\"judgment\":null,\"quote\":null,\"consult\":null,\"dispatch\":null,\"contract\":null,\"payment\":null}','2026-12-07 15:22:17.335','2026-12-07 15:22:17.335');
/*!40000 ALTER TABLE `apply_draft` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `company_bank_accounts`
--

DROP TABLE IF EXISTS `company_bank_accounts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `company_bank_accounts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_name` varchar(100) NOT NULL COMMENT '开户户名（公司全称）',
  `bank_name` varchar(100) NOT NULL COMMENT '开户行，如「中国工商银行杭州滨江支行」',
  `account_no` varchar(40) NOT NULL COMMENT '银行账号',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '1 默认收款账户 0 非默认',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司收款账户';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company_bank_accounts`
--

LOCK TABLES `company_bank_accounts` WRITE;
/*!40000 ALTER TABLE `company_bank_accounts` DISABLE KEYS */;
/*!40000 ALTER TABLE `company_bank_accounts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `contract_payment_schedule`
--

DROP TABLE IF EXISTS `contract_payment_schedule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `contract_payment_schedule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `contract_id` bigint NOT NULL COMMENT '属于哪份合同 → contracts.id',
  `installment_no` int NOT NULL COMMENT '期次，从 1 开始（1=预付款 2=尾款）',
  `stage_name` varchar(50) NOT NULL COMMENT '期次名称，如「预付款」「尾款」',
  `trigger_event` varchar(100) NOT NULL COMMENT '触发节点，如「合同签署完成」「演出前7天」「验收通过」',
  `due_date` date DEFAULT NULL COMMENT '应付日期，可空（按触发事件动态计算时）',
  `ratio` decimal(5,4) NOT NULL COMMENT '本期占合同总额比例，如 0.5000',
  `plan_amount` decimal(12,2) NOT NULL COMMENT '本期应付金额',
  `paid_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '本期累计实付金额',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待付/PARTIAL 部分已付/PAID 已付/OVERDUE 逾期',
  `paid_at` datetime(3) DEFAULT NULL COMMENT '本期结清时间',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_schedule_contract_installment` (`contract_id`,`installment_no`),
  CONSTRAINT `fk_schedule_contract` FOREIGN KEY (`contract_id`) REFERENCES `contracts` (`id`),
  CONSTRAINT `chk_schedule_ratio` CHECK ((`ratio` between 0 and 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同付款计划';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `contract_payment_schedule`
--

LOCK TABLES `contract_payment_schedule` WRITE;
/*!40000 ALTER TABLE `contract_payment_schedule` DISABLE KEYS */;
/*!40000 ALTER TABLE `contract_payment_schedule` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `contracts`
--

DROP TABLE IF EXISTS `contracts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `contracts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `contract_no` varchar(32) NOT NULL COMMENT '合同编号，如 HT20261108-0007',
  `order_id` bigint NOT NULL COMMENT '关联订单（唯一约束保证一单一合同）',
  `template_code` varchar(32) NOT NULL COMMENT '合同模板编码',
  `template_version` varchar(16) NOT NULL COMMENT '模板版本号：模板改版不影响已签老合同（版本快照）',
  `party_a_name` varchar(64) NOT NULL COMMENT '甲方（客户）名称快照',
  `party_a_id_type` varchar(16) DEFAULT NULL COMMENT '甲方证件类型：ID_CARD 身份证 / UNIFORM_CODE 统一社会信用代码',
  `party_a_id_no` varchar(32) DEFAULT NULL COMMENT '甲方证件号（真实系统应加密存储）',
  `party_a_contact` varchar(50) DEFAULT NULL COMMENT '甲方联系人',
  `party_a_phone` varchar(20) DEFAULT NULL COMMENT '甲方联系电话',
  `party_b_name` varchar(100) NOT NULL COMMENT '乙方（本公司）名称快照',
  `party_b_credit_code` varchar(32) DEFAULT NULL COMMENT '乙方统一社会信用代码快照',
  `total_amount` decimal(12,2) NOT NULL COMMENT '合同总金额（与订单总价一致的快照）',
  `payment_terms` varchar(500) NOT NULL COMMENT '付款条款文字快照，如「签约付50%，演出前7天付清尾款」',
  `sign_status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT 草稿/PENDING_SIGN 待签/SIGNED 已签/VOID 作废',
  `esign_flow_id` varchar(64) DEFAULT NULL COMMENT '电子签平台签署流程号（一期预留，暂不对接）',
  `seal_id` varchar(64) DEFAULT NULL COMMENT '电子签平台印章标识（章托管在平台，本地不建印章表）',
  `signed_pdf_url` varchar(255) DEFAULT NULL COMMENT '已签署合同 PDF 存档地址（过渡期由管理员上传）',
  `party_a_signed_at` datetime(3) DEFAULT NULL COMMENT '甲方签署时间',
  `party_b_signed_at` datetime(3) DEFAULT NULL COMMENT '乙方盖章时间',
  `signed_at` datetime(3) DEFAULT NULL COMMENT '合同整体生效时间（双方都签完）',
  `void_reason` varchar(255) DEFAULT NULL COMMENT '作废原因',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_contract_no` (`contract_no`),
  UNIQUE KEY `uk_contract_order` (`order_id`),
  CONSTRAINT `fk_contract_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电子合同';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `contracts`
--

LOCK TABLES `contracts` WRITE;
/*!40000 ALTER TABLE `contracts` DISABLE KEYS */;
/*!40000 ALTER TABLE `contracts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `order_events`
--

DROP TABLE IF EXISTS `order_events`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `event_type` varchar(32) NOT NULL COMMENT 'CREATE/PAY/ACCEPT/REJECT/START/COMPLETE/REFUND_APPLY ...',
  `from_status` varchar(32) DEFAULT NULL,
  `to_status` varchar(32) DEFAULT NULL,
  `actor_type` varchar(16) NOT NULL COMMENT 'USER / ADMIN / SYSTEM',
  `actor_id` bigint DEFAULT NULL COMMENT '多态引用，不建物理外键',
  `note` varchar(255) DEFAULT NULL COMMENT '时间线展示文案',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_events_order` (`order_id`,`id`),
  CONSTRAINT `fk_events_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单状态事件';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `order_events`
--

LOCK TABLES `order_events` WRITE;
/*!40000 ALTER TABLE `order_events` DISABLE KEYS */;
/*!40000 ALTER TABLE `order_events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `order_media`
--

DROP TABLE IF EXISTS `order_media`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_media` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `media_type` varchar(8) NOT NULL COMMENT 'PHOTO / VIDEO',
  `url` varchar(255) NOT NULL,
  `sort` int NOT NULL DEFAULT '0',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_media_order` (`order_id`),
  CONSTRAINT `fk_media_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单回传媒体';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `order_media`
--

LOCK TABLES `order_media` WRITE;
/*!40000 ALTER TABLE `order_media` DISABLE KEYS */;
/*!40000 ALTER TABLE `order_media` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `order_price_items`
--

DROP TABLE IF EXISTS `order_price_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_price_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `label` varchar(100) NOT NULL COMMENT '如「300 架基础价（含 10 分钟）」',
  `amount` decimal(12,2) NOT NULL,
  `sort` int NOT NULL DEFAULT '0',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_price_order` (`order_id`),
  CONSTRAINT `fk_price_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单价格明细';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `order_price_items`
--

LOCK TABLES `order_price_items` WRITE;
/*!40000 ALTER TABLE `order_price_items` DISABLE KEYS */;
/*!40000 ALTER TABLE `order_price_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `orders`
--

DROP TABLE IF EXISTS `orders`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(32) NOT NULL COMMENT '业务编号 D20261104-0023',
  `user_id` bigint NOT NULL,
  `status` varchar(32) NOT NULL DEFAULT 'PENDING_PAY' COMMENT 'PENDING_PAY/PARTIALLY_PAID/PENDING_ACCEPT/ACCEPTED/IN_SERVICE/COMPLETED/REVIEWED/CANCELLED/REFUNDING/REFUNDED（10 态，PARTIALLY_PAID=预付款已到、尾款未付）',
  `drone_count` int NOT NULL COMMENT '架次 100/200/300/500/1000',
  `duration_minutes` int NOT NULL COMMENT '表演时长（分钟）',
  `pattern_preset` json DEFAULT NULL COMMENT '预设图案 key 数组，如 ["heart"]',
  `custom_text` varchar(100) DEFAULT NULL COMMENT '定制文字',
  `custom_logo` varchar(255) DEFAULT NULL COMMENT '上传图文件名/URL',
  `addons` json DEFAULT NULL COMMENT '附加服务 key 数组',
  `occasion` varchar(50) DEFAULT NULL COMMENT '场合',
  `perform_date` date NOT NULL,
  `time_slot` varchar(20) NOT NULL COMMENT '如 19:00-20:00',
  `venue_id` bigint DEFAULT NULL,
  `venue_name` varchar(100) DEFAULT NULL COMMENT '场地快照：下单时的名称',
  `venue_address` varchar(200) DEFAULT NULL COMMENT '场地快照：地址',
  `venue_lng` decimal(10,6) DEFAULT NULL,
  `venue_lat` decimal(10,6) DEFAULT NULL,
  `contact_name` varchar(50) NOT NULL COMMENT '联系人（小对象摊平）',
  `contact_phone` varchar(20) NOT NULL,
  `total_amount` decimal(12,2) NOT NULL COMMENT '服务端计价结果',
  `pay_channel` varchar(16) DEFAULT NULL COMMENT 'WECHAT / ALIPAY',
  `pay_trade_no` varchar(64) DEFAULT NULL COMMENT '成功支付流水号（冗余展示，真身在 payments）',
  `paid_at` datetime(3) DEFAULT NULL,
  `accepted_by_admin_id` bigint DEFAULT NULL,
  `accepted_at` datetime(3) DEFAULT NULL,
  `started_at` datetime(3) DEFAULT NULL,
  `completed_at` datetime(3) DEFAULT NULL,
  `cancel_reason` varchar(255) DEFAULT NULL,
  `expire_at` datetime(3) NOT NULL COMMENT '支付截止 = 创建时间 + 15 分钟',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  `deleted` tinyint NOT NULL DEFAULT '0',
  `deleted_at` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_orders_user` (`user_id`),
  KEY `idx_orders_status` (`status`),
  KEY `idx_orders_perform` (`perform_date`,`time_slot`),
  KEY `fk_orders_venue` (`venue_id`),
  KEY `fk_orders_admin` (`accepted_by_admin_id`),
  CONSTRAINT `fk_orders_admin` FOREIGN KEY (`accepted_by_admin_id`) REFERENCES `admin_users` (`id`),
  CONSTRAINT `fk_orders_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_orders_venue` FOREIGN KEY (`venue_id`) REFERENCES `venues` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单主表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `orders`
--

LOCK TABLES `orders` WRITE;
/*!40000 ALTER TABLE `orders` DISABLE KEYS */;
/*!40000 ALTER TABLE `orders` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payments`
--

DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `schedule_id` bigint DEFAULT NULL COMMENT '合同付款计划期次 → contract_payment_schedule.id（逻辑外键，应用层保证；一次性支付为空）',
  `pay_method` varchar(16) NOT NULL DEFAULT 'ONLINE' COMMENT 'ONLINE 在线支付 / OFFLINE 对公转账（人工确认到账）',
  `channel` varchar(16) NOT NULL COMMENT 'ONLINE：WECHAT/ALIPAY；OFFLINE 时填 OFFLINE',
  `trade_no` varchar(64) DEFAULT NULL COMMENT '渠道流水号，发起时可空；对公转账填银行回单号',
  `amount` decimal(12,2) NOT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SUCCESS/FAILED/CLOSED',
  `fail_reason` varchar(255) DEFAULT NULL,
  `voucher_url` varchar(255) DEFAULT NULL COMMENT '线下付款凭证/银行回单图片地址，对公转账必填',
  `confirm_by_admin_id` bigint DEFAULT NULL COMMENT '线下到账确认员工 → admin_users.id（在线支付时为空）',
  `confirmed_at` datetime(3) DEFAULT NULL COMMENT '人工确认到账时间',
  `paid_at` datetime(3) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_pay_order` (`order_id`),
  KEY `idx_pay_schedule` (`schedule_id`),
  KEY `idx_pay_trade_no` (`trade_no`),
  KEY `fk_pay_confirm_admin` (`confirm_by_admin_id`),
  CONSTRAINT `fk_pay_confirm_admin` FOREIGN KEY (`confirm_by_admin_id`) REFERENCES `admin_users` (`id`),
  CONSTRAINT `fk_pay_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付流水';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `pricing_rule`
--

DROP TABLE IF EXISTS `pricing_rule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pricing_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `group_code` varchar(24) NOT NULL COMMENT '规则分组：tier/duration/addon/pattern/refund',
  `item_key` varchar(32) NOT NULL COMMENT '组内程序用 key：架次数/分钟数/英文 key/退款小时下限',
  `item_label` varchar(64) NOT NULL COMMENT '显示文案，如「100 架」「专属音乐编曲」',
  `item_value` decimal(14,4) NOT NULL DEFAULT '0.0000' COMMENT '数值：价格/加价/退款比例(0-1)；不加价项为 0',
  `extra` varchar(255) DEFAULT NULL COMMENT '附加说明：架次适用场景等',
  `sort` int NOT NULL DEFAULT '0' COMMENT '组内排序号，升序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1 启用 0 停用；停用后用户端拉取不到',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pricing_group_key` (`group_code`,`item_key`),
  KEY `idx_pricing_group_sort` (`group_code`,`status`,`sort`)
) ENGINE=InnoDB AUTO_INCREMENT=57 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计价规则（带价规则，按分组维护）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `pricing_rule`
--

LOCK TABLES `pricing_rule` WRITE;
/*!40000 ALTER TABLE `pricing_rule` DISABLE KEYS */;
INSERT INTO `pricing_rule` VALUES (1,'tier','100','100 架',18800.0000,'适合小型告白、生日惊喜',1,1,'2026-11-16 18:42:47.634','2026-11-21 11:13:14.844'),(2,'tier','1000','1000 架',98800.0000,'适合大型节庆、城市级表演',5,1,'2026-11-16 18:42:47.634','2026-11-16 18:42:47.634'),(3,'tier','200','200 架',28800.0000,'适合婚礼、周年庆典',2,1,'2026-11-16 18:42:47.634','2026-11-16 18:42:47.634'),(4,'tier','300','300 架',38800.0000,'适合大型求婚、品牌发布',3,1,'2026-11-16 18:42:47.634','2026-11-16 18:42:47.634'),(5,'tier','500','500 架',58800.0000,'适合企业年会、城市活动',4,1,'2026-11-16 18:42:47.634','2026-11-16 18:42:47.634'),(8,'duration','10','10 分钟（标准）',0.0000,'',1,1,'2026-11-16 18:42:47.640','2026-11-22 18:28:07.734'),(9,'duration','15','15 分钟',6000.0000,'',2,1,'2026-11-16 18:42:47.640','2026-11-22 18:28:07.734'),(10,'duration','20','20 分钟',12000.0000,'',3,1,'2026-11-16 18:42:47.640','2026-11-22 18:28:07.734'),(11,'addon','aerial','双机位航拍记录',3000.0000,'',3,1,'2026-11-16 18:42:47.642','2026-11-16 18:42:47.642'),(12,'addon','music','专属音乐编曲',1000.0000,'',1,1,'2026-11-16 18:42:47.642','2026-11-17 10:00:41.220'),(13,'addon','narration','现场旁白解说',2000.0000,'',2,1,'2026-11-16 18:42:47.642','2026-11-16 18:42:47.642'),(14,'addon','urgent','加急服务（48h 内安排）',8000.0000,'',4,1,'2026-11-16 18:42:47.642','2026-11-16 18:42:47.642'),(25,'refund','0','距表演不足 24 小时，不可退款',0.0000,'',4,1,'2026-11-16 18:42:47.648','2026-11-16 18:42:47.648'),(26,'refund','168','距表演 7 天以上，退 90%',0.9000,'',1,1,'2026-11-16 18:42:47.648','2026-11-18 16:40:12.932'),(27,'refund','24','距表演 1-3 天，退 20%',0.2000,'',3,1,'2026-11-16 18:42:47.648','2026-11-16 18:42:47.648'),(28,'refund','72','距表演 3-7 天，退 50%',0.5000,'',2,1,'2026-11-16 18:42:47.648','2026-11-16 18:42:47.648'),(51,'pattern','heart','爱心',0.0000,'',1,1,'2026-11-18 16:40:12.912','2026-11-18 17:15:02.889'),(52,'pattern','ring','钻戒',0.0000,'',2,1,'2026-11-18 16:40:12.913','2026-11-18 16:40:12.913'),(53,'pattern','star','星辰',0.0000,'',3,1,'2026-11-18 16:40:12.913','2026-11-18 16:40:12.913'),(54,'pattern','phoenix','凤凰',0.0000,'',4,1,'2026-11-18 16:40:12.913','2026-11-18 16:40:12.913'),(55,'pattern','rose','玫瑰',0.0000,'',5,1,'2026-11-18 16:40:12.913','2026-11-18 16:40:12.913'),(56,'pattern','moon','月亮船',0.0000,'',6,1,'2026-11-18 16:40:12.914','2026-11-18 16:40:12.914');
/*!40000 ALTER TABLE `pricing_rule` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `refunds`
--

DROP TABLE IF EXISTS `refunds`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `refunds` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `refund_no` varchar(32) NOT NULL,
  `reason` varchar(255) NOT NULL COMMENT '用户必填原因',
  `ratio` decimal(5,4) NOT NULL COMMENT '试算比例 1.0000/0.9000/0.5000/0.2000',
  `apply_amount` decimal(12,2) NOT NULL,
  `refund_amount` decimal(12,2) DEFAULT NULL COMMENT '审批时可改的实退额',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `prev_status` varchar(32) NOT NULL COMMENT '申请前订单状态，驳回回退用',
  `audit_by_admin_id` bigint DEFAULT NULL,
  `audit_note` varchar(255) DEFAULT NULL,
  `audited_at` datetime(3) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refund_no` (`refund_no`),
  KEY `idx_refund_order` (`order_id`),
  KEY `fk_refund_admin` (`audit_by_admin_id`),
  CONSTRAINT `fk_refund_admin` FOREIGN KEY (`audit_by_admin_id`) REFERENCES `admin_users` (`id`),
  CONSTRAINT `fk_refund_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `chk_refund_ratio` CHECK ((`ratio` between 0 and 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退款申请与审批';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `refunds`
--

LOCK TABLES `refunds` WRITE;
/*!40000 ALTER TABLE `refunds` DISABLE KEYS */;
/*!40000 ALTER TABLE `refunds` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `reviews`
--

DROP TABLE IF EXISTS `reviews`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reviews` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `stars` tinyint NOT NULL,
  `content` varchar(500) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_review_order` (`order_id`),
  KEY `idx_review_user` (`user_id`),
  CONSTRAINT `fk_review_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `fk_review_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `chk_review_stars` CHECK ((`stars` between 1 and 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单评价';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `reviews`
--

LOCK TABLES `reviews` WRITE;
/*!40000 ALTER TABLE `reviews` DISABLE KEYS */;
/*!40000 ALTER TABLE `reviews` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `schedule_days`
--

DROP TABLE IF EXISTS `schedule_days`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `schedule_days` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `schedule_date` date NOT NULL,
  `closed` tinyint NOT NULL DEFAULT '0' COMMENT '休整日标记',
  `slots` json DEFAULT NULL COMMENT '当日时段数组，NULL = 用默认时段',
  `note` varchar(100) DEFAULT NULL COMMENT '休整/节日说明',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_schedule_date` (`schedule_date`)
) ENGINE=InnoDB AUTO_INCREMENT=178 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='档期日配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `schedule_days`
--

LOCK TABLES `schedule_days` WRITE;
/*!40000 ALTER TABLE `schedule_days` DISABLE KEYS */;
INSERT INTO `schedule_days` VALUES (24,'2026-11-24',0,'[]','','2026-11-17 17:22:54.059','2026-11-18 15:33:43.936'),(25,'2026-11-26',0,NULL,'店庆包场','2026-11-17 17:22:54.229','2026-11-17 17:23:40.132'),(26,'2026-11-27',1,NULL,NULL,'2026-11-17 17:23:25.953','2026-11-18 15:33:43.957'),(27,'2026-11-28',0,NULL,'abc','2026-11-17 17:23:25.989','2026-11-17 17:23:25.989'),(28,'2026-11-30',1,NULL,'abc','2026-11-17 17:23:26.093','2026-11-18 15:33:44.024'),(29,'2026-12-01',0,NULL,'国 庆','2026-11-17 17:23:26.146','2026-11-17 17:23:26.146'),(70,'2026-11-25',0,'[\"19:00-20:00\", \"20:00-21:00\", \"21:00-22:00\"]','','2026-11-18 15:59:28.680','2026-11-21 11:13:14.847'),(100,'2027-02-11',0,NULL,NULL,'2026-11-18 16:55:51.591','2026-11-18 17:14:28.339'),(102,'2027-02-12',0,NULL,'','2026-11-18 16:56:02.921','2026-11-18 17:14:33.754');
/*!40000 ALTER TABLE `schedule_days` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_config`
--

DROP TABLE IF EXISTS `sys_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_key` varchar(64) NOT NULL COMMENT 'daily_limit / pay_expire_minutes ...',
  `config_value` json NOT NULL COMMENT '数字、数组都以 JSON 存放',
  `remark` varchar(255) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=151 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_config`
--

LOCK TABLES `sys_config` WRITE;
/*!40000 ALTER TABLE `sys_config` DISABLE KEYS */;
INSERT INTO `sys_config` VALUES (1,'pricing.custom_text_price','2000','空中文字定制加价（元，0-100000）','2026-11-16 18:51:51.203','2026-11-18 18:18:53.304'),(2,'pricing.custom_logo_price','5000','LOGO / 图片定制加价（元，0-100000）','2026-11-16 18:51:51.203','2026-11-17 09:59:33.850'),(9,'pay_expire_minutes','15','支付时限（分钟，1-120），订单 expire_at 据此计算','2026-11-16 19:02:44.504','2026-11-18 18:18:53.302'),(15,'schedule.default_slots','[\"19:00-20:00\", \"20:00-21:00\", \"21:00-22:00\"]','全局默认可接单时段（整点区间，单日未单独配置时沿用）','2026-11-16 19:06:42.006','2026-11-18 16:40:13.206'),(16,'schedule.booking_window_days','30','预约窗口（天，7-365），用户最多可预约未来 N 天','2026-11-16 19:06:42.006','2026-11-18 16:40:13.209'),(25,'pricing.tier_enabled','true','架次档位组总闸（false 时 H5 拉不到该组）','2026-11-17 11:17:07.481','2026-11-18 16:40:12.863'),(26,'pricing.duration_enabled','true','表演时长组总闸（false 时 H5 拉不到该组）','2026-11-17 11:17:07.481','2026-11-25 15:16:03.905'),(27,'pricing.addon_enabled','true','附加服务组总闸（false 时 H5 拉不到该组）','2026-11-17 11:17:07.481','2026-11-26 10:42:13.190'),(29,'pricing.refund_enabled','true','退款阶梯组总闸（false 时 H5 拉不到该组）','2026-11-17 11:17:07.481','2026-11-17 11:21:57.862'),(39,'pricing.pattern_enabled','true','预设图案组总闸（false 时 H5 拉不到该组）','2026-11-17 11:23:23.343','2026-11-17 11:23:23.343');
/*!40000 ALTER TABLE `sys_config` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_dict`
--

DROP TABLE IF EXISTS `sys_dict`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dict_code` varchar(32) NOT NULL COMMENT '字典编码，程序里引用它',
  `dict_name` varchar(32) NOT NULL COMMENT '显示名，如「架次档位」',
  `system_flag` tinyint NOT NULL DEFAULT '1' COMMENT '内置字典禁止删除',
  `remark` varchar(255) DEFAULT NULL,
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序号，升序；缺省按新增顺序（max+1）',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict`
--

LOCK TABLES `sys_dict` WRITE;
/*!40000 ALTER TABLE `sys_dict` DISABLE KEYS */;
INSERT INTO `sys_dict` VALUES (7,'order_status','订单状态',1,'订单生命周期状态枚举（通用字典用法示例，可按业务扩展）',7,'2026-11-16 10:50:23.415','2026-11-18 18:08:50.767'),(31,'venue_city','场地城市',1,'场地所在城市编码（H5 按城市查政策/审批/真高上限/天气），值需与原型 policy.js 的 CITIES 一致',2,'2026-11-21 14:35:59.346','2026-11-21 14:35:59.346'),(32,'venue_airspace','场地空域性质',1,'FIT 适飞空域 / CONTROLLED 管制空域；决定审批周期档、报价与判定结论',3,'2026-11-21 14:35:59.346','2026-11-21 15:11:55.349'),(33,'venue_permit','场地许可状态',1,'场地管理方同意证明的办理状态；判定单「场地许可」一条据此出 PASS/WARN/FAIL',4,'2026-11-21 14:35:59.346','2026-11-21 14:35:59.346'),(34,'venue_source_type','场地档案来源',1,'这条档案数据的来源类型；决定该不该拿它出确定结论（POI/策略估算不算实测）',5,'2026-11-21 15:15:19.477','2026-11-21 15:15:19.477');
/*!40000 ALTER TABLE `sys_dict` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_dict_item`
--

DROP TABLE IF EXISTS `sys_dict_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dict_code` varchar(32) NOT NULL COMMENT '所属字典',
  `item_key` varchar(32) NOT NULL COMMENT '程序用 key，如 100 / heart / WECHAT',
  `item_label` varchar(64) NOT NULL COMMENT '显示文案，如「100 架」',
  `item_value` decimal(14,4) DEFAULT NULL COMMENT '数值：价格 18800.0000 / 退款比例 0.9000；纯文案项为 NULL',
  `extra` varchar(255) DEFAULT NULL COMMENT '附加说明',
  `sort` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1 启用 0 停用',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_item` (`dict_code`,`item_key`),
  CONSTRAINT `fk_item_dict` FOREIGN KEY (`dict_code`) REFERENCES `sys_dict` (`dict_code`)
) ENGINE=InnoDB AUTO_INCREMENT=111 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典项';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict_item`
--

LOCK TABLES `sys_dict_item` WRITE;
/*!40000 ALTER TABLE `sys_dict_item` DISABLE KEYS */;
INSERT INTO `sys_dict_item` VALUES (26,'order_status','PENDING_PAY','待支付',0.0000,'',1,1,'2026-11-16 10:50:23.450','2026-11-18 16:40:13.018'),(27,'order_status','PENDING_ACCEPT','待接单',0.0000,'',2,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(28,'order_status','ACCEPTED','已接单',0.0000,'',3,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(29,'order_status','IN_SERVICE','执行中',0.0000,'',4,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(30,'order_status','COMPLETED','已完成',0.0000,'',5,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(31,'order_status','REVIEWED','已评价',0.0000,'',6,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(32,'order_status','CANCELLED','已取消',0.0000,'',7,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(33,'order_status','REFUNDING','退款中',0.0000,'',8,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(34,'order_status','REFUNDED','已退款',0.0000,'',9,1,'2026-11-16 10:50:23.450','2026-11-16 10:50:23.450'),(80,'venue_city','KM','昆明',0.0000,'昆明市人民政府 · 昆政发〔2026〕10 号',1,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(81,'venue_city','BS','保山',0.0000,'保山市适飞空域范围通告（2025-12-25）',2,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(82,'venue_city','LC','临沧',0.0000,'临沧市适飞空域范围通告（已重新公布，待核实文号）',3,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(83,'venue_city','QJ','曲靖',0.0000,'曲靖市适飞空域（文号待核实）',4,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(84,'venue_city','YX','玉溪',0.0000,'玉溪市适飞空域（文号待核实）',5,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(85,'venue_city','DL','大理',0.0000,'大理州适飞空域（文号待核实）',6,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(86,'venue_city','LJ','丽江',0.0000,'丽江市适飞空域（文号待核实）',7,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(87,'venue_city','BN','西双版纳',0.0000,'西双版纳州适飞空域（文号待核实）',8,1,'2026-11-21 14:35:59.354','2026-11-21 14:35:59.354'),(88,'venue_airspace','FIT','适飞空域',0.0000,'落在市级以上政府公布的适飞空域内，真高上限按城市 ceilingM',1,1,'2026-11-21 14:35:59.360','2026-11-21 15:11:55.343'),(89,'venue_airspace','CONTROLLED','管制空域',0.0000,'不在适飞空域内，须按管制空域申请（审批周期取 large 档）',2,1,'2026-11-21 14:35:59.360','2026-11-21 15:11:55.346'),(90,'venue_permit','GRANTED','已取得同意证明',0.0000,'已取得场地管理方书面同意（备案内容第七项）',1,1,'2026-11-21 14:35:59.370','2026-11-21 14:35:59.370'),(91,'venue_permit','PENDING','办理中',0.0000,'同意证明办理中，判定单出预警',2,1,'2026-11-21 14:35:59.370','2026-11-21 14:35:59.370'),(92,'venue_permit','NONE','未取得',0.0000,'未取得同意证明，判定单不通过，需甲方协调或改场地',3,1,'2026-11-21 14:35:59.370','2026-11-21 14:35:59.370'),(106,'venue_source_type','SURVEY','现场实测',0.0000,'实测物理条件，可支撑容量与判定结论',1,1,'2026-11-21 15:15:19.558','2026-11-21 15:15:19.558'),(107,'venue_source_type','GOV_DOC','政府公告',0.0000,'适飞空域/净空保护区等政府公告，需录文号与生效日',2,1,'2026-11-21 15:15:19.558','2026-11-21 15:15:19.558'),(108,'venue_source_type','OFFLINE_PERMIT','线下许可文件',0.0000,'管理方同意证明、评估报告等线下文件',3,1,'2026-11-21 15:15:19.558','2026-11-21 15:15:19.558'),(109,'venue_source_type','POI','地图兴趣点',0.0000,'仅点位来自地图，物理条件未知',4,1,'2026-11-21 15:15:19.558','2026-11-21 15:15:19.558'),(110,'venue_source_type','STRATEGY','策略估算',0.0000,'按区域策略推算，未实测，不得出确定结论',5,1,'2026-11-21 15:15:19.558','2026-11-21 15:15:19.558');
/*!40000 ALTER TABLE `sys_dict_item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `openid` varchar(64) DEFAULT NULL COMMENT '微信 openid，演示阶段可空',
  `nickname` varchar(64) NOT NULL COMMENT '昵称',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像 URL',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号（真实系统应加密存储）',
  `gender` tinyint NOT NULL DEFAULT '0' COMMENT '0 未知 / 1 男 / 2 女',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '软删除：0 正常 1 已删',
  `deleted_at` datetime(3) DEFAULT NULL,
  `merged_into` bigint DEFAULT NULL COMMENT '账号合并：被并入的主账号 users.id；NULL=正常账号，非 NULL=影子账号（不物理删除，订单审计可追溯）',
  `merged_at` datetime(3) DEFAULT NULL COMMENT '合并时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_openid` (`openid`),
  KEY `idx_users_phone` (`phone`),
  KEY `idx_users_merged_into` (`merged_into`)
) ENGINE=InnoDB AUTO_INCREMENT=1075 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='C 端用户';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1001,NULL,'追风的李先生',NULL,'13812346601',1,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1002,NULL,'甜甜圈小姐',NULL,'13712342209',2,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1003,NULL,'星辰大海',NULL,'13912348832',1,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1004,NULL,'Ann',NULL,'18612343315',2,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1005,NULL,'老王不老王',NULL,'15012347742',1,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1006,NULL,'一颗奶糖',NULL,'15912341180',2,'2026-08-21 11:39:19.912','2026-11-19 11:39:19.912',0,NULL,NULL,NULL),(1038,NULL,'用户8000',NULL,'13800138000',0,'2026-11-21 10:40:44.290','2026-11-21 10:40:44.290',0,NULL,NULL,NULL),(1039,NULL,'用户5368',NULL,'13929065368',0,'2026-11-21 10:44:33.620','2026-11-21 10:44:33.620',0,NULL,NULL,NULL),(1040,NULL,'用户3954',NULL,'13429303954',0,'2026-11-21 10:48:31.657','2026-11-21 10:48:31.657',0,NULL,NULL,NULL),(1041,NULL,'用户4773',NULL,'13329344773',0,'2026-11-21 10:49:12.374','2026-11-21 10:49:12.374',0,NULL,NULL,NULL),(1042,NULL,'用户8790',NULL,'13429488790',0,'2026-11-21 10:51:36.465','2026-11-21 10:51:36.465',0,NULL,NULL,NULL),(1043,NULL,'用户2983',NULL,'13429512983',0,'2026-11-21 10:52:00.576','2026-11-21 10:52:00.576',0,NULL,NULL,NULL),(1045,NULL,'用户0000',NULL,'13800000000',0,'2026-11-21 11:54:04.775','2026-11-21 11:54:04.775',0,NULL,NULL,NULL),(1051,NULL,'用户1234',NULL,'13800001234',0,'2026-11-22 17:50:02.760','2026-11-22 17:50:02.760',0,NULL,NULL,NULL),(1052,NULL,'用户4882',NULL,'13923264882',0,'2026-11-22 23:26:48.852','2026-11-22 23:26:48.852',0,NULL,NULL,NULL),(1062,NULL,'用户1111',NULL,'13900001111',0,'2026-11-23 01:43:57.607','2026-11-23 01:43:57.607',0,NULL,NULL,NULL),(1066,NULL,'用户8000',NULL,'13800008000',0,'2026-11-25 16:42:38.934','2026-11-25 16:42:38.934',0,NULL,NULL,NULL),(1067,NULL,'用户0001',NULL,'13800000001',0,'2026-11-25 19:45:56.319','2026-11-25 19:45:56.319',0,NULL,NULL,NULL);
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `venues`
--

DROP TABLE IF EXISTS `venues`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `venues` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `address` varchar(200) NOT NULL,
  `lng` decimal(10,6) DEFAULT NULL COMMENT '经度',
  `lat` decimal(10,6) DEFAULT NULL COMMENT '纬度',
  `city` varchar(8) DEFAULT NULL COMMENT '所在城市编码，取值见字典 venue_city（KM/DL/LJ/BS/BN/LC/QJ/YX）',
  `airspace` varchar(16) DEFAULT NULL COMMENT '空域性质：fit 适飞 / controlled 管制（字典 venue_airspace）',
  `height_m` int DEFAULT NULL COMMENT '表演真高（m），与城市 ceilingM 对比决定是否转管制报批',
  `clear_radius_m` int DEFAULT NULL COMMENT '实测净空中心半径（m），团体标准要求 ≥ 500',
  `edge_ratio` decimal(4,2) DEFAULT NULL COMMENT '边缘水平距离 / 飞行高度（倍），团体标准要求 ≥ 1.5',
  `launch_area_m2` int DEFAULT NULL COMMENT '起降区面积（m²），要求 ≥ 2 × 集群展开面积',
  `projection_margin_m` int DEFAULT NULL COMMENT '画面垂直投射地面边界外延（m），武汉规范要求 ≥ 30',
  `circle_ok` tinyint NOT NULL DEFAULT '0' COMMENT '圈层防护是否落实：1 落实 / 0 需补建',
  `crowd` int DEFAULT NULL COMMENT '场地默认观众规模（人），未填观众数时兜底',
  `power` varchar(64) DEFAULT NULL COMMENT '供电条件，如「市电（380V/60A）」「发电机（需自备）」',
  `distance_to_city_km` decimal(6,1) DEFAULT NULL COMMENT '距市区（km），报价后勤档：> 30 / > 10 分档',
  `daily_capacity` int DEFAULT NULL COMMENT '该场地每日可接单数（日历容量）',
  `slot_capacity` int DEFAULT NULL COMMENT '该场地单时段容量（日历容量）',
  `max_drones_cap` int DEFAULT NULL COMMENT '场地硬上限（架），与面积算出的上限取小',
  `permit` varchar(16) DEFAULT NULL COMMENT '场地管理方许可：GRANTED 已取得 / PENDING 办理中 / NONE 未取得（字典 venue_permit）',
  `official_eval_done` tinyint NOT NULL DEFAULT '0' COMMENT '是否已做过初次活动可行性评估：1 已做（二次活动不重做）/ 0 未做',
  `uses_specific_frequency` tinyint NOT NULL DEFAULT '0' COMMENT '是否使用型号核准的特定频率：1 是（免频率许可）/ 0 否',
  `emc_complex` tinyint NOT NULL DEFAULT '0' COMMENT '电磁环境是否复杂：1 复杂（判定不通过）/ 0 无强干扰源',
  `border` tinyint NOT NULL DEFAULT '0' COMMENT '是否边境地区：1 是（涉边境管制空域）',
  `border_distance_km` int DEFAULT NULL COMMENT '距国（边）境距离（km），配合 border 出条款',
  `airport_zone` tinyint NOT NULL DEFAULT '0' COMMENT '是否机场净空保护区：1 是（判定预警 + 判定费 +600）',
  `is_virtual` tinyint NOT NULL DEFAULT '1' COMMENT '未实测场地标记：1 未实测（只给预判定 + 待实地勘察，不出容量）/ 0 已实测。新建场地默认 1',
  `note` varchar(255) DEFAULT NULL COMMENT '场地档案备注（合规依据、实测结论）',
  `source_type` varchar(16) DEFAULT NULL COMMENT '数据来源类型（字典 venue_source_type）：POI/SURVEY/GOV_DOC/OFFLINE_PERMIT/STRATEGY',
  `source_ref` varchar(200) DEFAULT NULL COMMENT '来源引用：政府公告文号、评估报告编号、许可文件号',
  `measured_at` date DEFAULT NULL COMMENT '实测日期；来源是文件时填文件生效日期',
  `valid_until` date DEFAULT NULL COMMENT '有效期至；NULL = 未登记（不因未知降级，但不得宣称仍在有效期）',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  `deleted` tinyint NOT NULL DEFAULT '0',
  `deleted_at` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=167 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预设场地';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `venues`
--

LOCK TABLES `venues` WRITE;
/*!40000 ALTER TABLE `venues` DISABLE KEYS */;
INSERT INTO `venues` VALUES (96,'滇池国际会展中心广场','昆明市 · 滇池路 148 号',102.685100,24.961200,'KM','CONTROLLED',150,520,1.60,9200,34,1,1500,'市电（380V/60A）',6.0,2,1,1000,'GRANTED',1,1,0,0,NULL,1,0,'机场净空外围，属管制空域；管理方已出具同意证明；初次活动前已由公安机关会同空管、气象、无线电管理等部门完成可行性评估','GOV_DOC','昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）','2026-06-15',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 15:26:05.744',0,NULL),(97,'海埂大坝观景平台','昆明市 · 滇池路海埂大坝',102.661200,24.940500,'KM','FIT',110,600,1.80,6400,30,1,800,'市电（380V/40A）',12.0,2,1,400,'GRANTED',1,1,0,0,NULL,0,0,'落入昆明市适飞空域（昆政发〔2026〕10 号，2026-06-15 落款；原昆政发〔2026〕1 号已同步停用）','GOV_DOC','昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）','2026-06-15',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 16:41:07.019',0,NULL),(98,'洱海生态公园东岸草坪','大理市 · 洱海生态廊道才村段',100.193500,25.704200,'DL','FIT',120,480,1.40,7800,30,0,1200,'发电机（需自备）',18.0,1,1,500,'PENDING',0,1,1,0,NULL,0,0,'净空中心半径不足 500 m（东侧有 10 kV 线路，属强电磁干扰源）；圈层防护缓冲区未达 20 m；初次活动前可行性评估未做','GOV_DOC','大政发〔2026〕2号（2026-02-09 公布并实施；省级新版空域 2026-05-14 启用，未见大理更新版）','2026-02-09',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 15:26:05.744',0,NULL),(100,'施甸县城中心广场','保山市 · 施甸县姚关镇',99.391200,24.721500,'BS','FIT',120,560,1.70,5200,30,1,600,'市电（380V/40A）',45.0,1,1,300,'GRANTED',0,1,0,1,38,0,0,'边境地区：需取得有权的空中交通管理机构批准（云南草案第二十五条）；国界线我方一侧 25000 m 内航测航摄需省人民政府同意。适用保山市 2025-12-25 公布的适飞空域；省级新版空域已于 2026-05-14 启用，未见保山更新版，实际以 UOM 图层为准','GOV_DOC','保山市适飞空域范围通告（2025-12-25 落款，无文号）','2025-12-25',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 15:26:05.744',0,NULL),(101,'告庄西双景大金塔广场','景洪市 · 告庄西双景',100.801200,22.013500,'BN','CONTROLLED',130,510,1.50,6800,32,1,2200,'市电（380V/60A）',4.0,2,1,600,'GRANTED',1,1,0,1,62,1,0,'边境地区 + 机场净空外围；夜间灯光条件好（夜间或低能见度须开启灯光系统并保持良好状态，条例第三十二条第七项）','GOV_DOC','西双版纳州适飞空域范围通告（2026-05-13 发布，2026-05-14 零时启用，无文号）','2026-05-13',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 15:26:05.744',0,NULL),(102,'临翔区市民广场','临沧市 · 临翔区文华路',100.085600,23.889500,'LC','FIT',115,540,1.60,4600,30,1,500,'市电（380V/40A）',3.0,1,1,250,'GRANTED',1,1,0,1,75,0,0,'边境地区需取得有权空管机构批准；场地实测数据完整，可承接 250 架以内','GOV_DOC','临沧市适飞空域范围通告（2026-05-18 落款，无文号；系优化调整版）','2026-05-18',NULL,1,'2026-11-21 15:26:05.744','2026-11-21 15:26:05.744',0,NULL),(151,'ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff','',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,1,1,NULL,NULL,0,0,0,0,NULL,0,1,NULL,NULL,NULL,NULL,NULL,1,'2026-12-07 18:07:27.334','2026-12-07 18:07:27.449',1,'2026-12-07 18:07:27.449'),(152,'T-VERIFY-legal-coord','',120.100000,30.200000,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,1,1,NULL,NULL,0,0,0,0,NULL,0,1,NULL,NULL,NULL,NULL,NULL,0,'2026-12-07 18:07:27.643','2026-12-07 18:07:27.761',1,'2026-12-07 18:07:27.761'),(165,'ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff','',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,1,1,NULL,NULL,0,0,0,0,NULL,0,1,NULL,NULL,NULL,NULL,NULL,1,'2026-12-07 18:11:13.781','2026-12-07 18:11:13.970',1,'2026-12-07 18:11:13.970'),(166,'T-VERIFY-legal-coord','',120.100000,30.200000,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,1,1,NULL,NULL,0,0,0,0,NULL,0,1,NULL,NULL,NULL,NULL,NULL,0,'2026-12-07 18:11:14.300','2026-12-07 18:11:14.492',1,'2026-12-07 18:11:14.492');
/*!40000 ALTER TABLE `venues` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-09 10:39:33
