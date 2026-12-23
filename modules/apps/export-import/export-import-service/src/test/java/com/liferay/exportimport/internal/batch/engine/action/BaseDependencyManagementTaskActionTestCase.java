/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.batch.engine.action;

import com.liferay.exportimport.content.processor.ExportImportContentProcessor;
import com.liferay.exportimport.content.processor.ExportImportContentProcessorRegistryUtil;
import com.liferay.exportimport.internal.lar.ExportImportDescriptorThreadLocal;
import com.liferay.exportimport.internal.lar.PortletDataContextThreadLocal;
import com.liferay.exportimport.kernel.lar.ExportImportThreadLocal;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.exportimport.vulcan.batch.engine.ExportImportVulcanBatchEngineTaskItemDelegate;
import com.liferay.petra.lang.SafeCloseable;
import com.liferay.portal.kernel.module.util.SystemBundleUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import org.mockito.MockedStatic;
import org.mockito.Mockito;

import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;

/**
 * @author Daniel Sanz
 */
public abstract class BaseDependencyManagementTaskActionTestCase {

	@Before
	public void setUp() throws Exception {
		BundleContext bundleContext = SystemBundleUtil.getBundleContext();

		_frameworkUtilMockedStatic.when(
			() -> FrameworkUtil.getBundle(
				ExportImportContentProcessorRegistryUtil.class)
		).thenReturn(
			bundleContext.getBundle()
		);

		_exportImportContentProcessorRegistryUtilMockedStatic =
			Mockito.mockStatic(ExportImportContentProcessorRegistryUtil.class);

		for (String contentProcessorType : _CONTENT_PROCESSOR_TYPES) {
			_addExportImportContentProcessor(contentProcessorType);
		}

		Mockito.when(
			_exportImportDescriptor.getReferences()
		).thenReturn(
			HashMapBuilder.put(
				_FIELD_NAMES[0], _CONTENT_PROCESSOR_TYPES
			).put(
				_FIELD_NAMES[1], _CONTENT_PROCESSOR_TYPES
			).build()
		);
	}

	@After
	public void tearDown() {
		_exportImportContentProcessorRegistryUtilMockedStatic.close();
		_exportImportThreadLocalMockedStatic.close();
		_frameworkUtilMockedStatic.close();
	}

	@Test
	public void testRun() throws Exception {
		_exportImportThreadLocalMockedStatic.when(
			this::isInProcess
		).thenReturn(
			true
		);

		Item item = _run();

		Assert.assertEquals(
			_getProcessedContent(_CONTENTS[0], _CONTENT_PROCESSOR_TYPES.length),
			item.getPropertyValue(_FIELD_NAMES[0]));
		Assert.assertEquals(
			HashMapBuilder.put(
				_KEYS[0],
				_getProcessedContent(
					_CONTENTS[1], _CONTENT_PROCESSOR_TYPES.length)
			).put(
				_KEYS[1],
				_getProcessedContent(
					_CONTENTS[2], _CONTENT_PROCESSOR_TYPES.length)
			).build(),
			item.getPropertyValue(_FIELD_NAMES[1]));

		_verifyReplaceContentReferences(_CONTENTS[0]);
		_verifyReplaceContentReferences(_CONTENTS[1]);
		_verifyReplaceContentReferences(_CONTENTS[2]);

		Mockito.verifyNoMoreInteractions(
			_exportImportContentProcessors.toArray());
	}

	@Test
	public void testRunOutsideProcess() throws Exception {
		_exportImportThreadLocalMockedStatic.when(
			this::isInProcess
		).thenReturn(
			false
		);

		_run();

		Mockito.verifyNoInteractions(_exportImportContentProcessors.toArray());
	}

	public static class Item {

		public Object getPropertyValue(String name) {
			return _properties.get(name);
		}

		public void setPropertyValue(String name, Object value) {
			_properties.put(name, value);
		}

		private final Map<String, Object> _properties = new HashMap<>();

	}

	protected abstract boolean isInProcess();

	protected abstract String replaceContentReferences(
			ExportImportContentProcessor<String> exportImportContentProcessor,
			String content, PortletDataContext portletDataContext)
		throws Exception;

	protected abstract void run(Item item) throws Exception;

	private void _addExportImportContentProcessor(String contentProcessorType)
		throws Exception {

		ExportImportContentProcessor<String> exportImportContentProcessor =
			Mockito.mock(ExportImportContentProcessor.class);

		Mockito.when(
			replaceContentReferences(
				exportImportContentProcessor, Mockito.anyString(),
				Mockito.eq(_portletDataContext))
		).thenAnswer(
			invocation -> contentProcessorType + invocation.getArgument(0)
		);

		_exportImportContentProcessorRegistryUtilMockedStatic.when(
			() ->
				ExportImportContentProcessorRegistryUtil.
					getExportImportContentProcessorByContentProcessorType(
						contentProcessorType)
		).thenReturn(
			exportImportContentProcessor
		);

		_exportImportContentProcessors.add(exportImportContentProcessor);
	}

	private String _getProcessedContent(
		String content, int contentProcessorsCount) {

		for (int i = 0; i < contentProcessorsCount; i++) {
			content = _CONTENT_PROCESSOR_TYPES[i] + content;
		}

		return content;
	}

	private Item _run() throws Exception {
		Item item = new Item();

		item.setPropertyValue(_FIELD_NAMES[0], _CONTENTS[0]);
		item.setPropertyValue(
			_FIELD_NAMES[1],
			HashMapBuilder.put(
				_KEYS[0], _CONTENTS[1]
			).put(
				_KEYS[1], _CONTENTS[2]
			).build());

		try (SafeCloseable safeCloseable1 =
				ExportImportDescriptorThreadLocal.
					setExportImportDescriptorWithSafeCloseable(
						_exportImportDescriptor);
			SafeCloseable safeCloseable2 =
				PortletDataContextThreadLocal.
					setPortletDataContextWithSafeCloseable(
						_portletDataContext)) {

			run(item);
		}

		return item;
	}

	private void _verifyReplaceContentReferences(String content)
		throws Exception {

		replaceContentReferences(
			Mockito.verify(_exportImportContentProcessors.get(0)),
			_getProcessedContent(content, 0), _portletDataContext);
		replaceContentReferences(
			Mockito.verify(_exportImportContentProcessors.get(1)),
			_getProcessedContent(content, 1), _portletDataContext);
	}

	private static final String[] _CONTENT_PROCESSOR_TYPES = {
		RandomTestUtil.randomString(), RandomTestUtil.randomString()
	};

	private static final String[] _CONTENTS = {
		RandomTestUtil.randomString(), RandomTestUtil.randomString(),
		RandomTestUtil.randomString()
	};

	private static final String[] _FIELD_NAMES = {
		RandomTestUtil.randomString(), RandomTestUtil.randomString()
	};

	private static final String[] _KEYS = {
		RandomTestUtil.randomString(), RandomTestUtil.randomString()
	};

	private MockedStatic<ExportImportContentProcessorRegistryUtil>
		_exportImportContentProcessorRegistryUtilMockedStatic;
	private final List<ExportImportContentProcessor<String>>
		_exportImportContentProcessors = new ArrayList<>();
	private final
		ExportImportVulcanBatchEngineTaskItemDelegate.ExportImportDescriptor<?>
			_exportImportDescriptor = Mockito.mock(
				ExportImportVulcanBatchEngineTaskItemDelegate.
					ExportImportDescriptor.class);
	private final MockedStatic<ExportImportThreadLocal>
		_exportImportThreadLocalMockedStatic = Mockito.mockStatic(
			ExportImportThreadLocal.class);
	private final MockedStatic<FrameworkUtil> _frameworkUtilMockedStatic =
		Mockito.mockStatic(FrameworkUtil.class);
	private final PortletDataContext _portletDataContext = Mockito.mock(
		PortletDataContext.class);

}