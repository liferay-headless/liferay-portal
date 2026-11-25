/**
 * SPDX-FileCopyrightText: (c) 2025 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.object.field.util.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.dynamic.data.mapping.expression.DDMExpressionFactory;
import com.liferay.object.constants.ObjectFieldConstants;
import com.liferay.object.constants.ObjectFieldSettingConstants;
import com.liferay.object.constants.ObjectRelationshipConstants;
import com.liferay.object.exception.ObjectFieldReadOnlyException;
import com.liferay.object.field.builder.DateObjectFieldBuilder;
import com.liferay.object.field.builder.ObjectFieldBuilder;
import com.liferay.object.field.builder.PicklistObjectFieldBuilder;
import com.liferay.object.field.builder.TextObjectFieldBuilder;
import com.liferay.object.field.setting.builder.ObjectFieldSettingBuilder;
import com.liferay.object.field.util.ObjectFieldUtil;
import com.liferay.object.model.ObjectField;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.test.AssertUtils;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.Time;
import com.liferay.portal.test.rule.FeatureFlag;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;
import com.liferay.portal.vulcan.util.LocalizedMapUtil;

import java.sql.Timestamp;

import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Natahaly Gomes
 */
@RunWith(Arquillian.class)
public class ObjectFieldUtilTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Test
	public void testValidateAddOnlyObjectFields() throws Exception {
		ObjectField objectField = new TextObjectFieldBuilder(
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).name(
			"textObjectField"
		).readOnly(
			ObjectFieldConstants.READ_ONLY_TRUE
		).required(
			true
		).build();

		Assert.assertTrue(ObjectFieldUtil.isAddOnly(objectField));
		Assert.assertFalse(
			ObjectFieldUtil.isReadOnly(
				_ddmExpressionFactory, null, objectField,
				RandomTestUtil.randomLong()));

		String value = RandomTestUtil.randomString();

		ObjectFieldUtil.validateReadOnlyObjectFields(
			_ddmExpressionFactory, Collections.singletonList(objectField),
			HashMapBuilder.<String, Object>put(
				objectField.getName(), value
			).build());

		Map<String, Object> existingValues = HashMapBuilder.<String, Object>put(
			objectField.getName(), value
		).build();

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field textObjectField is read only",
			() -> ObjectFieldUtil.validateAddOnlyObjectFields(
				existingValues, Collections.singletonList(objectField),
				HashMapBuilder.<String, Object>put(
					objectField.getName(), RandomTestUtil.randomString()
				).build()));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field textObjectField is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, existingValues,
				Collections.singletonList(objectField),
				HashMapBuilder.<String, Object>put(
					objectField.getName(), RandomTestUtil.randomString()
				).build()));

		ObjectFieldUtil.validateAddOnlyObjectFields(
			existingValues, Collections.singletonList(objectField),
			Collections.emptyMap());
		ObjectFieldUtil.validateAddOnlyObjectFields(
			existingValues, Collections.singletonList(objectField),
			HashMapBuilder.<String, Object>put(
				objectField.getName(), value
			).build());

		// Read only object field that is not required

		objectField.setRequired(false);

		Assert.assertFalse(ObjectFieldUtil.isAddOnly(objectField));
		Assert.assertTrue(
			ObjectFieldUtil.isReadOnly(
				_ddmExpressionFactory, null, objectField,
				RandomTestUtil.randomLong()));

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field textObjectField is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, Collections.singletonList(objectField),
				HashMapBuilder.<String, Object>put(
					objectField.getName(), value
				).build()));

		ObjectFieldUtil.validateAddOnlyObjectFields(
			existingValues, Collections.singletonList(objectField),
			HashMapBuilder.<String, Object>put(
				objectField.getName(), RandomTestUtil.randomString()
			).build());

		_testValidateAddOnlyObjectFieldsWithDateObjectField();
		_testValidateAddOnlyObjectFieldsWithLocalizedObjectField();
		_testValidateAddOnlyObjectFieldsWithPicklistObjectField();
	}

	@FeatureFlag("LPD-108620")
	@Test
	public void testValidateReadOnlyObjectFields() throws PortalException {
		long value = RandomTestUtil.randomInt();

		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_AGGREGATION, value, value + 1);

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field objectFieldName is read only",
			() -> _validateReadOnlyObjectFields(
				ObjectFieldConstants.BUSINESS_TYPE_ATTACHMENT, value,
				value + 1));

		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_ATTACHMENT, value, value);
		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_ATTACHMENT, value,
			String.valueOf(value));
		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_ATTACHMENT, value,
			Collections.singletonMap("id", value));
		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_ATTACHMENT, value,
			JSONUtil.put("id", String.valueOf(value)));

		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_AUTO_INCREMENT, value,
			value + 1);
		_validateReadOnlyObjectFields(
			ObjectFieldConstants.BUSINESS_TYPE_FORMULA, value, value + 1);

		// Conditional read only

		ObjectField objectField = new TextObjectFieldBuilder(
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).localized(
			true
		).name(
			"textObjectField"
		).readOnly(
			ObjectFieldConstants.READ_ONLY_CONDITIONAL
		).readOnlyConditionExpression(
			"not(isEmpty(textObjectField))"
		).build();

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field textObjectField is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, _getValues(objectField),
				Collections.singletonList(objectField),
				_getValues(objectField)));

		Map<String, Object> values = _getValues(objectField);

		ObjectFieldUtil.validateReadOnlyObjectFields(
			_ddmExpressionFactory, values,
			Collections.singletonList(objectField),
			HashMapBuilder.<String, Object>putAll(
				values
			).put(
				objectField.getName(), RandomTestUtil.randomString()
			).build());

		_testValidateReadOnlyObjectFieldsWithObjectRelationship(
			ObjectRelationshipConstants.TYPE_ONE_TO_MANY);
		_testValidateReadOnlyObjectFieldsWithObjectRelationship(
			ObjectRelationshipConstants.TYPE_ONE_TO_ONE);
	}

	private Map<String, Object> _getValues(ObjectField objectField) {
		return HashMapBuilder.<String, Object>put(
			objectField.getI18nObjectFieldName(),
			HashMapBuilder.put(
				"en_US", RandomTestUtil.randomString()
			).put(
				"pt_BR", RandomTestUtil.randomString()
			).build()
		).put(
			objectField.getName(), RandomTestUtil.randomString()
		).build();
	}

	private void _testValidateAddOnlyObjectFieldsWithDateObjectField()
		throws Exception {

		ObjectField objectField = new DateObjectFieldBuilder(
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).name(
			"dateObjectField"
		).readOnly(
			ObjectFieldConstants.READ_ONLY_TRUE
		).required(
			true
		).build();

		Date date = RandomTestUtil.nextDate();

		Timestamp timestamp = new Timestamp(date.getTime());

		_validateAddOnlyObjectFields(timestamp, objectField, date);

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field dateObjectField is read only",
			() -> _validateAddOnlyObjectFields(
				timestamp, objectField, new Date(date.getTime() + Time.DAY)));
	}

	private void _testValidateAddOnlyObjectFieldsWithLocalizedObjectField()
		throws Exception {

		ObjectField objectField = new TextObjectFieldBuilder(
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).localized(
			true
		).name(
			"localizedObjectField"
		).readOnly(
			ObjectFieldConstants.READ_ONLY_TRUE
		).required(
			true
		).build();

		Assert.assertTrue(ObjectFieldUtil.isAddOnly(objectField));

		String enValue = RandomTestUtil.randomString();
		String esValue = RandomTestUtil.randomString();

		Map<String, Object> existingValues = HashMapBuilder.<String, Object>put(
			objectField.getName(), enValue
		).put(
			objectField.getI18nObjectFieldName(),
			HashMapBuilder.put(
				"en_US", enValue
			).put(
				"es_ES", esValue
			).build()
		).build();

		_validateAddOnlyLocalizedObjectField(
			existingValues,
			HashMapBuilder.put(
				"en_US", enValue
			).put(
				"es_ES", esValue
			).build(),
			objectField, enValue);
		_validateAddOnlyLocalizedObjectField(
			existingValues,
			HashMapBuilder.put(
				"en_US", enValue
			).put(
				"es_ES", esValue
			).put(
				"pt_BR", StringPool.BLANK
			).build(),
			objectField, null);
		_validateAddOnlyLocalizedObjectField(
			existingValues, null, objectField, null);

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field localizedObjectField is read only",
			() -> _validateAddOnlyLocalizedObjectField(
				existingValues,
				HashMapBuilder.put(
					"en_US", enValue
				).build(),
				objectField, null));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field localizedObjectField is read only",
			() -> _validateAddOnlyLocalizedObjectField(
				existingValues,
				HashMapBuilder.put(
					"en_US", enValue
				).put(
					"es_ES", RandomTestUtil.randomString()
				).build(),
				objectField, null));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field localizedObjectField is read only",
			() -> _validateAddOnlyLocalizedObjectField(
				existingValues,
				HashMapBuilder.put(
					"en_US", enValue
				).put(
					"es_ES", esValue
				).put(
					"pt_BR", RandomTestUtil.randomString()
				).build(),
				objectField, null));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field localizedObjectField is read only",
			() -> _validateAddOnlyLocalizedObjectField(
				existingValues, null, objectField,
				RandomTestUtil.randomString()));
	}

	private void _testValidateAddOnlyObjectFieldsWithPicklistObjectField()
		throws Exception {

		ObjectField objectField = new PicklistObjectFieldBuilder(
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).listTypeDefinitionId(
			RandomTestUtil.randomLong()
		).name(
			"picklistObjectField"
		).readOnly(
			ObjectFieldConstants.READ_ONLY_TRUE
		).required(
			true
		).build();

		String key = RandomTestUtil.randomString();

		_validateAddOnlyObjectFields(
			key, objectField,
			HashMapBuilder.put(
				"key", key
			).put(
				"name", RandomTestUtil.randomString()
			).build());
		_validateAddOnlyObjectFields(key, objectField, key);

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field picklistObjectField is read only",
			() -> _validateAddOnlyObjectFields(
				key, objectField,
				Collections.singletonMap(
					"key", RandomTestUtil.randomString())));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field picklistObjectField is read only",
			() -> _validateAddOnlyObjectFields(
				key, objectField, RandomTestUtil.randomString()));
	}

	private void _testValidateReadOnlyObjectFieldsWithObjectRelationship(
			String type)
		throws PortalException {

		String objectRelationshipERCObjectFieldName =
			"a" + RandomTestUtil.randomString();

		ObjectField relationshipObjectField = new ObjectFieldBuilder(
		).businessType(
			ObjectFieldConstants.BUSINESS_TYPE_RELATIONSHIP
		).dbType(
			ObjectFieldConstants.DB_TYPE_LONG
		).labelMap(
			LocalizedMapUtil.getLocalizedMap(RandomTestUtil.randomString())
		).name(
			"a" + RandomTestUtil.randomString()
		).objectFieldSettings(
			Collections.singletonList(
				new ObjectFieldSettingBuilder(
				).name(
					ObjectFieldSettingConstants.
						NAME_OBJECT_RELATIONSHIP_ERC_OBJECT_FIELD_NAME
				).value(
					objectRelationshipERCObjectFieldName
				).build())
		).readOnly(
			ObjectFieldConstants.READ_ONLY_TRUE
		).relationshipType(
			type
		).build();

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field " + relationshipObjectField.getName() +
				" is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, new HashMap<>(),
				Collections.singletonList(relationshipObjectField),
				HashMapBuilder.<String, Object>put(
					relationshipObjectField.getName(),
					RandomTestUtil.randomLong()
				).build()));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field " + relationshipObjectField.getName() +
				" is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, new HashMap<>(),
				Collections.singletonList(relationshipObjectField),
				HashMapBuilder.<String, Object>put(
					objectRelationshipERCObjectFieldName,
					RandomTestUtil.randomString()
				).build()));

		String externalReferenceCode = RandomTestUtil.randomString();

		Map<String, Object> existingValues = HashMapBuilder.<String, Object>put(
			objectRelationshipERCObjectFieldName, externalReferenceCode
		).put(
			relationshipObjectField.getName(), RandomTestUtil.randomLong()
		).build();

		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field " + relationshipObjectField.getName() +
				" is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, existingValues,
				Collections.singletonList(relationshipObjectField),
				Collections.singletonMap(
					objectRelationshipERCObjectFieldName, null)));
		AssertUtils.assertFailure(
			ObjectFieldReadOnlyException.class,
			"Object field " + relationshipObjectField.getName() +
				" is read only",
			() -> ObjectFieldUtil.validateReadOnlyObjectFields(
				_ddmExpressionFactory, existingValues,
				Collections.singletonList(relationshipObjectField),
				HashMapBuilder.<String, Object>put(
					objectRelationshipERCObjectFieldName,
					RandomTestUtil.randomString()
				).build()));

		ObjectFieldUtil.validateReadOnlyObjectFields(
			_ddmExpressionFactory, existingValues,
			Collections.singletonList(relationshipObjectField),
			HashMapBuilder.<String, Object>put(
				objectRelationshipERCObjectFieldName, externalReferenceCode
			).build());

		int objectRelationshipId = RandomTestUtil.randomInt();

		ObjectFieldUtil.validateReadOnlyObjectFields(
			_ddmExpressionFactory,
			HashMapBuilder.<String, Object>put(
				objectRelationshipERCObjectFieldName, externalReferenceCode
			).put(
				relationshipObjectField.getName(),
				Long.valueOf(objectRelationshipId)
			).build(),
			Collections.singletonList(relationshipObjectField),
			HashMapBuilder.<String, Object>put(
				relationshipObjectField.getName(),
				Integer.valueOf(objectRelationshipId)
			).build());
	}

	private void _validateAddOnlyLocalizedObjectField(
			Map<String, Object> existingValues,
			Map<String, String> localizedValues, ObjectField objectField,
			Object value)
		throws PortalException {

		Map<String, Object> values = new HashMap<>();

		if (value != null) {
			values.put(objectField.getName(), value);
		}

		if (localizedValues != null) {
			values.put(objectField.getI18nObjectFieldName(), localizedValues);
		}

		ObjectFieldUtil.validateAddOnlyObjectFields(
			existingValues, Collections.singletonList(objectField), values);
	}

	private void _validateAddOnlyObjectFields(
			Object existingValue, ObjectField objectField, Object value)
		throws PortalException {

		ObjectFieldUtil.validateAddOnlyObjectFields(
			Collections.singletonMap(objectField.getName(), existingValue),
			Collections.singletonList(objectField),
			Collections.singletonMap(objectField.getName(), value));
	}

	private void _validateReadOnlyObjectFields(
			String businessType, Object existingValue, Object value)
		throws PortalException {

		ObjectFieldUtil.validateReadOnlyObjectFields(
			_ddmExpressionFactory,
			HashMapBuilder.<String, Object>put(
				"objectFieldName", existingValue
			).build(),
			Collections.singletonList(
				new ObjectFieldBuilder(
				).businessType(
					businessType
				).dbType(
					ObjectFieldConstants.DB_TYPE_STRING
				).labelMap(
					RandomTestUtil.randomLocaleStringMap()
				).name(
					"objectFieldName"
				).readOnly(
					ObjectFieldConstants.READ_ONLY_TRUE
				).build()),
			Collections.singletonMap("objectFieldName", value));
	}

	@Inject
	private DDMExpressionFactory _ddmExpressionFactory;

}