package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ECard;
import com.amy.shopadmin.domain.entity.ECardGroup;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.mapper.ECardGroupMapper;
import com.amy.shopadmin.mapper.ECardMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台电子卡券分组。
 * 原版无独立菜单；所有写操作通过 authorityCheckSubPermissionName=eCardManage 与电子卡券共用权限，
 * 因此这里统一使用 shop:eCard:* 权限点。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/eCardGroup")
public class ECardGroupController extends BaseController {

    private final ECardGroupMapper mapper;
    private final ECardMapper eCardMapper;
    private final ProductMapper productMapper;

    @RequiresPermissions("shop:eCard:query")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer isUse) {
        List<ECardGroup> list = mapper.selectList(Wrappers.<ECardGroup>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), ECardGroup::getGroupName, keyword)
                .eq(isUse != null, ECardGroup::getIsUse, isUse)
                .orderByDesc(ECardGroup::getGroupId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    /** 启用中的分组下拉（不分页） */
    @RequiresPermissions("shop:eCard:query")
    @GetMapping("/cardList")
    public R<List<ECardGroup>> cardList() {
        return R.ok(mapper.selectList(Wrappers.<ECardGroup>lambdaQuery()
                .select(ECardGroup::getGroupId, ECardGroup::getGroupName)
                .eq(ECardGroup::getIsUse, 1)
                .orderByDesc(ECardGroup::getGroupId)));
    }

    @RequiresPermissions("shop:eCard:query")
    @GetMapping("/detail")
    public R<ECardGroup> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:eCard:add")
    @Log(title = "卡券分组", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ECardGroup entity) {
        String groupName = entity.getGroupName() == null ? "" : entity.getGroupName().trim();
        if (groupName.isEmpty()) return R.fail("请输入分组名称");
        if (mapper.selectCount(Wrappers.<ECardGroup>lambdaQuery()
                .eq(ECardGroup::getGroupName, groupName)) > 0) {
            return R.fail("分组名称已存在");
        }
        long now = System.currentTimeMillis() / 1000;
        entity.setGroupId(null);
        entity.setGroupName(groupName);
        if (entity.getShopId() == null) entity.setShopId(0);
        if (entity.getIsUse() == null) entity.setIsUse(0);
        entity.setAddTime((int) now);
        entity.setUpTime((int) now);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:eCard:edit")
    @Log(title = "卡券分组", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ECardGroup entity) {
        if (entity.getGroupId() == null) return R.fail("分组不存在");
        ECardGroup exists = mapper.selectById(entity.getGroupId());
        if (exists == null) return R.fail("分组不存在");
        String groupName = entity.getGroupName() == null ? "" : entity.getGroupName().trim();
        if (groupName.isEmpty()) return R.fail("请输入分组名称");
        if (mapper.selectCount(Wrappers.<ECardGroup>lambdaQuery()
                .eq(ECardGroup::getGroupName, groupName)
                .ne(ECardGroup::getGroupId, entity.getGroupId())) > 0) {
            return R.fail("分组名称已存在");
        }
        entity.setGroupName(groupName);
        entity.setUpTime((int) (System.currentTimeMillis() / 1000));
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:eCard:edit")
    @Log(title = "卡券分组", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!List.of("group_name", "is_use").contains(field)) return R.fail("field 参数错误");
        ECardGroup entity = new ECardGroup();
        entity.setGroupId(id);
        entity.setUpTime((int) (System.currentTimeMillis() / 1000));
        switch (field) {
            case "group_name" -> {
                String groupName = val == null ? "" : val.trim();
                if (groupName.isEmpty()) return R.fail("请输入分组名称");
                if (mapper.selectCount(Wrappers.<ECardGroup>lambdaQuery()
                        .eq(ECardGroup::getGroupName, groupName)
                        .ne(ECardGroup::getGroupId, id)) > 0) {
                    return R.fail("分组名称已存在");
                }
                entity.setGroupName(groupName);
            }
            case "is_use" -> entity.setIsUse(Integer.valueOf(val));
            default -> {
                return R.fail("field 参数错误");
            }
        }
        return R.ok(mapper.updateById(entity) > 0);
    }

    /** 批量导入卡密：支持 xlsx / xls / csv / txt，第一列卡号、第二列卡密 */
    @RequiresPermissions("shop:eCard:edit")
    @Log(title = "电子卡券导入", businessType = BusinessType.IMPORT)
    @PostMapping("/import")
    public R<Map<String, Object>> importCards(@RequestParam Integer groupId,
                                              @RequestParam("file") MultipartFile file) {
        if (groupId == null || groupId <= 0) return R.fail("请选择要导入的卡券分组");
        if (mapper.selectById(groupId) == null) return R.fail("卡券分组不存在");
        if (file == null || file.isEmpty()) return R.fail("请上传文件");
        if (file.getSize() > 10L * 1024 * 1024) return R.fail("文件不能超过 10MB");

        List<String[]> rows;
        try {
            rows = parseRows(file);
        } catch (Exception e) {
            return R.fail("文件解析失败，请检查文件格式：" + e.getMessage());
        }
        if (rows.isEmpty()) return R.fail("文件内容为空，请检查文件");

        Set<String> existing = new LinkedHashSet<>();
        for (ECard card : eCardMapper.selectList(Wrappers.<ECard>lambdaQuery()
                .select(ECard::getCardNumber)
                .eq(ECard::getGroupId, groupId))) {
            if (card.getCardNumber() != null) existing.add(card.getCardNumber().trim());
        }

        List<String> errors = new ArrayList<>();
        List<ECard> toInsert = new ArrayList<>();
        int failed = 0;
        long now = System.currentTimeMillis() / 1000;
        for (int i = 0; i < rows.size(); i++) {
            String[] row = rows.get(i);
            String cardNumber = clean(row.length > 0 ? row[0] : null);
            String cardPwd = clean(row.length > 1 ? row[1] : null);
            int lineNo = i + 1;
            if (cardNumber.isEmpty() || cardPwd.isEmpty()) {
                failed++;
                errors.add("第" + lineNo + "行卡号或卡密为空");
                continue;
            }
            if (!existing.add(cardNumber)) {
                failed++;
                errors.add("第" + lineNo + "行卡号重复：" + cardNumber);
                continue;
            }
            ECard card = new ECard();
            card.setGroupId(groupId);
            card.setCardNumber(cardNumber);
            card.setCardPwd(cardPwd);
            card.setIsUse(0);
            card.setOrderId(0);
            card.setOrderItemId(0);
            card.setAddTime((int) now);
            card.setUpTime((int) now);
            toInsert.add(card);
        }
        for (ECard card : toInsert) {
            eCardMapper.insert(card);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", rows.size());
        result.put("success", toInsert.size());
        result.put("failed", failed);
        result.put("errors", errors.subList(0, Math.min(errors.size(), 20)));
        if (toInsert.isEmpty()) {
            String detail = errors.isEmpty()
                    ? "没有可导入的数据"
                    : String.join("；", errors.subList(0, Math.min(errors.size(), 10)));
            return R.fail(result, "导入失败：" + detail);
        }
        String msg = "成功导入 " + toInsert.size() + " 条" + (failed > 0 ? "，跳过 " + failed + " 条" : "");
        return R.ok(result, msg);
    }

    @RequiresPermissions("shop:eCard:remove")
    @Log(title = "卡券分组", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (hasOnShelfProduct(Collections.singletonList(id))) {
            return R.fail("商品表中有关联该分组的上架商品，请先下架商品后再删除");
        }
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:eCard:remove")
    @Log(title = "卡券分组", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (hasOnShelfProduct(ids)) {
            return R.fail("选中的分组中存在关联上架商品的记录，请先下架商品后再删除");
        }
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }

    /** 分组是否被上架商品关联（卡密商品 card_group_id） */
    private boolean hasOnShelfProduct(Collection<Integer> groupIds) {
        return productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .in(Product::getCardGroupId, groupIds)
                .eq(Product::getProductStatus, 1)
                .and(w -> w.isNull(Product::getIsDelete).or().eq(Product::getIsDelete, 0))) > 0;
    }

    /** 解析导入文件（跳过表头与空行），返回 [卡号, 卡密] 列表 */
    private List<String[]> parseRows(MultipartFile file) throws Exception {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        byte[] bytes = file.getBytes();
        List<String[]> rows = new ArrayList<>();
        if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
                Sheet sheet = workbook.getNumberOfSheets() > 0 ? workbook.getSheetAt(0) : null;
                if (sheet == null) return rows;
                DataFormatter formatter = new DataFormatter();
                for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    Cell first = row.getCell(0, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    Cell second = row.getCell(1, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    String c0 = first == null ? "" : formatter.formatCellValue(first);
                    String c1 = second == null ? "" : formatter.formatCellValue(second);
                    addRow(rows, c0, c1);
                }
            }
        } else {
            String text = decodeText(bytes);
            for (String line : text.split("\\r?\\n")) {
                if (line.trim().isEmpty()) continue;
                String[] cols;
                if (line.contains("\t") || line.contains(",") || line.contains(";")) {
                    cols = line.split("[\\t,;]", -1);
                } else {
                    cols = line.trim().split("\\s+");
                }
                addRow(rows, cols.length > 0 ? cols[0] : "", cols.length > 1 ? cols[1] : "");
            }
        }
        return rows;
    }

    private void addRow(List<String[]> rows, String c0, String c1) {
        String cardNumber = clean(c0);
        String cardPwd = clean(c1);
        if (cardNumber.isEmpty() && cardPwd.isEmpty()) return;
        // 首行表头（卡号/卡密/卡券名称等）自动跳过
        if (rows.isEmpty() && isHeader(cardNumber, cardPwd)) return;
        rows.add(new String[]{cardNumber, cardPwd});
    }

    private boolean isHeader(String c0, String c1) {
        String a = c0.toLowerCase();
        String b = c1.toLowerCase();
        return a.contains("卡号") || a.contains("卡券") || a.contains("card") || b.contains("卡密") || b.contains("密码");
    }

    private String clean(String value) {
        if (value == null) return "";
        return value.replace("\uFEFF", "").trim();
    }

    private String decodeText(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (Exception e) {
            return new String(bytes, Charset.forName("GBK"));
        }
    }
}
