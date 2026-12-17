import request from './request'

// ==================== 病区房间（病室）与床位维护 ====================
// 空间三级：病区(sys_ward) → 房间(sys_ward_room) → 床位(sys_bed.room_id)
// 床位号由后端按「房间号-床序」生成，前端不拼床号。

// 病区下的房间树（房间 + 房间内床位）
export function getWardRoomList(wardId) {
    return request.get('/patient/bedCenter/room/listByWard', {params: {wardId}})
}

// 房间新增/修改（id 为空走新增；sortNo 留空由后端排到末尾）
export function upsertWardRoom(data) {
    return request.post('/patient/bedCenter/room/upsert', data)
}

// 删除房间（房间下还有床位时后端会拒绝）
export function deleteWardRoom(id) {
    return request.delete('/patient/bedCenter/room/deleteById', {params: {id}})
}

// 床位新增/修改；bedNo 留空时按「房间号-床序」自动生成
export function upsertWardBed(data) {
    return request.post('/patient/bedCenter/room/bed/upsert', data)
}

// 删除床位（占用中的后端会拒绝）
export function deleteWardBed(bedId) {
    return request.delete('/patient/bedCenter/room/bed/deleteById', {params: {bedId}})
}
