# 示例数据

`timetable.example.json` 是计划中的导入格式（v0），当前版本还没有导入 UI。

- `dayOfWeek`：1=周一，7=周日。
- `startPeriod` / `endPeriod`：1..12。
- `weeks`：`1-16`、`1-16单`、`1-16双`、`1,3,5-9`。
- `colorIndex`：0 橙、1 绿、2 蓝、3 粉、4 紫、5 青。

拿到真实课表后，先按这个格式整理，导入器会做校验、预览和事务写入。
