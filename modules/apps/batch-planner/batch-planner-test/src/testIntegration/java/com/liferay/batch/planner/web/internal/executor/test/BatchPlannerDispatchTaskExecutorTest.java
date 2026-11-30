/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.planner.web.internal.executor.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.batch.planner.constants.BatchPlannerPlanConstants;
import com.liferay.batch.planner.model.BatchPlannerPlan;
import com.liferay.batch.planner.service.BatchPlannerPlanLocalService;
import com.liferay.dispatch.executor.BaseDispatchTaskExecutor;
import com.liferay.dispatch.executor.DispatchTaskExecutor;
import com.liferay.dispatch.executor.DispatchTaskExecutorOutput;
import com.liferay.dispatch.model.DispatchTrigger;
import com.liferay.dispatch.service.DispatchTriggerLocalService;
import com.liferay.portal.kernel.model.Company;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.test.TestInfo;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.CompanyTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.util.UnicodePropertiesBuilder;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import java.io.File;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Brian Wulbern
 */
@RunWith(Arquillian.class)
public class BatchPlannerDispatchTaskExecutorTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Test
	@TestInfo("LPD-118329")
	public void testDoExecute() throws Exception {
		_company = CompanyTestUtil.addCompany();

		User user = UserTestUtil.addCompanyAdminUser(_company);

		BatchPlannerPlan batchPlannerPlan =
			_batchPlannerPlanLocalService.addBatchPlannerPlan(
				user.getUserId(), false,
				BatchPlannerPlanConstants.EXTERNAL_TYPE_CSV, "file://",
				"com.liferay.headless.admin.user.dto.v1_0.Account",
				RandomTestUtil.randomString(), 0, null, true);

		File file = _file.createTempFile("csv");

		_file.write(file, RandomTestUtil.randomString());

		DispatchTrigger dispatchTrigger =
			_dispatchTriggerLocalService.createDispatchTrigger(
				RandomTestUtil.nextLong());

		dispatchTrigger.setCompanyId(_company.getCompanyId());
		dispatchTrigger.setUserId(user.getUserId());
		dispatchTrigger.setDispatchTaskSettingsUnicodeProperties(
			UnicodePropertiesBuilder.put(
				"batchPlannerPlanId",
				String.valueOf(batchPlannerPlan.getBatchPlannerPlanId())
			).put(
				"external-file-url", file.getAbsolutePath()
			).build());
		dispatchTrigger.setName(RandomTestUtil.randomString());

		int batchPlannerPlansCount =
			_batchPlannerPlanLocalService.getBatchPlannerPlansCount();

		BaseDispatchTaskExecutor baseDispatchTaskExecutor =
			(BaseDispatchTaskExecutor)_dispatchTaskExecutor;

		try {
			baseDispatchTaskExecutor.doExecute(
				dispatchTrigger, new DispatchTaskExecutorOutput());

			Assert.fail();
		}
		catch (PrincipalException principalException) {
			Assert.assertNotNull(principalException);
		}

		Assert.assertEquals(
			batchPlannerPlansCount,
			_batchPlannerPlanLocalService.getBatchPlannerPlansCount());
		Assert.assertTrue(file.exists());
	}

	@Inject
	private BatchPlannerPlanLocalService _batchPlannerPlanLocalService;

	@DeleteAfterTestRun
	private Company _company;

	@Inject(filter = "dispatch.task.executor.name=batch-planner-executor-name")
	private DispatchTaskExecutor _dispatchTaskExecutor;

	@Inject
	private DispatchTriggerLocalService _dispatchTriggerLocalService;

	@Inject
	private com.liferay.portal.kernel.util.File _file;

}