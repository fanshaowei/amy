package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.ECard;
import com.amy.shopadmin.mapper.ECardGroupMapper;
import com.amy.shopadmin.mapper.ECardMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台电子卡券 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/eCard")
public class ECardController extends BaseController {

    private final ECardMapper mapper;
    private final ECardGroupMapper groupMapper;

    @RequiresPermissions("shop:eCard:query")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Integer groupId,
                                 @RequestParam(required = false) Integer isUse) {
        List<ECard> list = mapper.selectList(Wrappers.<ECard>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), ECard::getCardNumber, keyword)
                .eq(groupId != null && groupId > 0, ECard::getGroupId, groupId)
                .eq(isUse != null, ECard::getIsUse, isUse)
                .orderByDesc(ECard::getCardId));
        return R.ok(new TableDataInfo(list, list.size()));
    }

    @RequiresPermissions("shop:eCard:query")
    @GetMapping("/detail")
    public R<ECard> detail(@RequestParam Integer id) {
        return R.ok(mapper.selectById(id));
    }

    @RequiresPermissions("shop:eCard:add")
    @Log(title = "电子卡券", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody ECard entity) {
        if (entity.getGroupId() == null || entity.getGroupId() <= 0) return R.fail("请选择所属分组");
        if (groupMapper.selectById(entity.getGroupId()) == null) return R.fail("所属分组不存在");
        String cardNumber = entity.getCardNumber() == null ? "" : entity.getCardNumber().trim();
        if (cardNumber.isEmpty()) return R.fail("请输入卡号");
        if (mapper.selectCount(Wrappers.<ECard>lambdaQuery()
                .eq(ECard::getGroupId, entity.getGroupId())
                .eq(ECard::getCardNumber, cardNumber)) > 0) {
            return R.fail("该分组下卡号已存在");
        }
        long now = System.currentTimeMillis() / 1000;
        entity.setCardId(null);
        entity.setCardNumber(cardNumber);
        entity.setCardPwd(entity.getCardPwd() == null ? "" : entity.getCardPwd().trim());
        if (entity.getIsUse() == null) entity.setIsUse(0);
        entity.setOrderId(0);
        entity.setOrderItemId(0);
        entity.setAddTime((int) now);
        entity.setUpTime((int) now);
        return R.ok(mapper.insert(entity) > 0);
    }

    @RequiresPermissions("shop:eCard:edit")
    @Log(title = "电子卡券", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody ECard entity) {
        if (entity.getCardId() == null) return R.fail("卡券不存在");
        ECard exists = mapper.selectById(entity.getCardId());
        if (exists == null) return R.fail("卡券不存在");
        if (exists.getOrderId() != null && exists.getOrderId() > 0) {
            return R.fail("该卡券已被使用，无法修改");
        }
        Integer groupId = entity.getGroupId() != null ? entity.getGroupId() : exists.getGroupId();
        if (groupId == null || groupId <= 0) return R.fail("请选择所属分组");
        if (groupMapper.selectById(groupId) == null) return R.fail("所属分组不存在");
        String cardNumber = entity.getCardNumber() == null ? "" : entity.getCardNumber().trim();
        if (cardNumber.isEmpty()) return R.fail("请输入卡号");
        if (mapper.selectCount(Wrappers.<ECard>lambdaQuery()
                .eq(ECard::getGroupId, groupId)
                .eq(ECard::getCardNumber, cardNumber)
                .ne(ECard::getCardId, entity.getCardId())) > 0) {
            return R.fail("该分组下卡号已存在");
        }
        entity.setGroupId(groupId);
        entity.setCardNumber(cardNumber);
        entity.setCardPwd(entity.getCardPwd() == null ? "" : entity.getCardPwd().trim());
        entity.setUpTime((int) (System.currentTimeMillis() / 1000));
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:eCard:edit")
    @Log(title = "电子卡券", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field, @RequestParam String val) {
        if (!List.of("is_use").contains(field)) return R.fail("field 参数错误");
        ECard exists = mapper.selectById(id);
        if (exists == null) return R.fail("卡券不存在");
        if (exists.getOrderId() != null && exists.getOrderId() > 0) {
            return R.fail("该卡券已被使用，无法修改");
        }
        int isUse;
        try {
            isUse = Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return R.fail("状态参数错误");
        }
        if (isUse != 0 && isUse != 1) return R.fail("状态参数错误");
        ECard entity = new ECard();
        entity.setCardId(id);
        entity.setIsUse(isUse);
        entity.setUpTime((int) (System.currentTimeMillis() / 1000));
        return R.ok(mapper.updateById(entity) > 0);
    }

    @RequiresPermissions("shop:eCard:remove")
    @Log(title = "电子卡券", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        ECard exists = mapper.selectById(id);
        if (exists == null) return R.ok(false);
        if (exists.getOrderId() != null && exists.getOrderId() > 0) {
            return R.fail("该卡券已被使用，无法删除");
        }
        return R.ok(mapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:eCard:remove")
    @Log(title = "电子卡券", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if (mapper.selectCount(Wrappers.<ECard>lambdaQuery()
                .in(ECard::getCardId, ids)
                .gt(ECard::getOrderId, 0)) > 0) {
            return R.fail("选中的卡券中包含已使用的卡券，无法删除");
        }
        return R.ok(mapper.deleteBatchIds(ids) > 0);
    }
}
