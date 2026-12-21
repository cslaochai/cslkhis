-- 21-专项质控与专科管理（路径·抗菌药物·VTE·营养·体检·透析·监护） 铺底导入（依赖顺序见文件名，同域内互不依赖）

SET NAMES utf8mb4;

SOURCE ./biz_antibiotic_alias.sql;
SOURCE ./biz_antibiotic_auth.sql;
SOURCE ./biz_dialysis_machine.sql;
SOURCE ./biz_pathway.sql;
SOURCE ./biz_pathway_step.sql;
