/**
 * 床旁固定设备（床垫 / 监护仪）与床位的对齐口径。
 *
 * 设备台账只有 bedNo 与 location，没有 ward_id；而同一科室下的一/二/三病区床号会重复
 * （消化内科一病区 09 床和消化内科二病区 09 床是两张床）。只按 bedNo 对设备，一定会串床：
 * 二病区 09 床空着，却挂上了一病区 09 床床垫的心率呼吸。
 *
 * 因此匹配必须同时满足两段：
 *   1. 床号相同；
 *   2. 设备 location 里写明的是这张床所属的病区（例如「消化内科一病区 09床」）。
 *
 * location 没写到具体病区时返回 false —— 宁可不认这台设备，也不跨病区猜。
 * 长期方案是台账补 ward_id 强外键；在补列之前，location 是唯一的病区定位信息。
 */
export const normBedNo = (no) => String(no == null ? '' : no).trim().replace(/^0+/, '');

export const deviceMatchesBed = (dev, bed) => {
    if (!dev || !bed) return false;
    if (!dev.bedNo || !bed.bedNo) return false;
    if (normBedNo(dev.bedNo) !== normBedNo(bed.bedNo)) return false;
    const wardName = String(bed.wardName || '').trim();
    const location = String(dev.location || '');
    if (!wardName || !location) return false;
    return location.includes(wardName);
};
